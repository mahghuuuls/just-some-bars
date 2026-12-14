package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Style;
import com.mahghuuuls.justsomebars.api.v1.Hud;
import com.mahghuuuls.justsomebars.api.v1.FoodClaim;
import com.mahghuuuls.justsomebars.api.v1.Feedback;
import com.mahghuuuls.justsomebars.core.FeedbackPolicy.Preset;
import java.util.function.LongSupplier;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** A frame freezes both the readers and their display decisions until the final draw. */
public final class ProviderRegistry extends Hud {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private final Thread client = Thread.currentThread();
    private final Map<String, Slot> slots = new HashMap<>();
    private List<Slot> ordered;
    private List<Slot> frame = Collections.emptyList();
    private final BooleanSupplier current;
    private final Function<String, Double> attributes;
    private final BiConsumer<String, Throwable> report;
    private boolean capturing;
    private FoodClaim food;
    private final Supplier<Object> session;
    private final LongSupplier clock;
    private final SurvivalLayout layout;
    private final Map<String, FeedbackPolicy> policies = new HashMap<>();

    public ProviderRegistry(BooleanSupplier current, Function<String, Double> attributes,
                            BiConsumer<String, Throwable> report) {
        this(current, attributes, report, () -> current.getAsBoolean() ? current : null,
                () -> System.nanoTime() / 1_000_000L);
    }

    public ProviderRegistry(BooleanSupplier current, Function<String, Double> attributes,
                            BiConsumer<String, Throwable> report, Supplier<Object> session, LongSupplier clock) {
        this(current, attributes, report, session, clock, new SurvivalLayout());
    }

    public ProviderRegistry(BooleanSupplier current, Function<String, Double> attributes,
                            BiConsumer<String, Throwable> report, Supplier<Object> session, LongSupplier clock,
                            SurvivalLayout layout) {
        this.layout = layout;
        this.session = session;
        this.clock = clock;
        this.current = current;
        this.attributes = attributes;
        this.report = report;
    }

    public void preset(Preset value) {
        layout.effects.preset(value);
        if (value == Preset.OFF) slots.values().forEach(Slot::cancel);
    }

    public void configure(String id, FeedbackPolicy policy) {
        if (policy == null) policies.remove(id);
        else policies.put(id, policy);
        Slot slot = slots.get(id);
        if (slot != null) slot.cancel();
    }

    public void start() {
        install();
    }

    public java.util.Set<String> registered() { return java.util.Collections.unmodifiableSet(slots.keySet()); }

    public boolean foodClaimed() { return food != null; }

    @Override protected FoodClaim acquireFood(String source) {
        if (Thread.currentThread() != client || food != null) return FoodClaim.REJECTED;
        food = new FoodClaim() {
            public boolean active() { return Thread.currentThread() == client && food == this; }
            public void close() {
                if (Thread.currentThread() != client) throw new IllegalStateException("Release on client thread");
                if (food == this) food = null;
            }
        };
        return food;
    }

    @Override protected Double attributeValue(String name) {
        return attributes.apply(name);
    }

    @Override protected Registration.Result acceptStyle(String source, Style style) {
        if (Thread.currentThread() != client) return Registration.Result.WRONG_THREAD;
        return layout.styles.register(source, style, message -> report.accept(message, null));
    }

    @Override protected Registration accept(String source, Entry entry, Supplier<Reading> reader) {
        if (Thread.currentThread() != client) return rejected(Registration.Result.WRONG_THREAD);
        if (source == null || source.trim().isEmpty() || reader == null || !valid(entry)) {
            report.accept("Invalid HUD registration from " + source, null);
            return rejected(Registration.Result.INVALID);
        }
        Slot slot = new Slot(source, entry, reader);
        Slot previous = slots.putIfAbsent(entry.id, slot);
        if (previous == null) {
            ordered = null;
            return slot;
        }
        report.accept("Duplicate " + entry.id + " from " + source + ", held by " + previous.source, null);
        return rejected(Registration.Result.DUPLICATE);
    }

    private static boolean valid(Entry e) {
        return e != null && e.id != null && ID.matcher(e.id).matches() && !e.id.startsWith("justsomebars:")
                && e.label != null && !e.label.trim().isEmpty() && e.side != null
                && (e.icon == null || ID.matcher(e.icon).matches())
                && e.modes.contains(Entry.Mode.VALUE) && e.modes.contains(e.preferred)
                && (!e.modes.contains(Entry.Mode.SEGMENTED) || (e.segments >= 2 && e.segments <= 38));
    }

    public void clearFrame() {
        for (Slot slot : frame) {
            slot.row = slot.projected = null;
            slot.effective = null;
            if (!slot.disabled) slot.failure = null;
        }
        frame = Collections.emptyList();
        capturing = false;
    }

    public void capture() { capture(layout); }

    public void capture(SurvivalLayout rendering) {
        clearFrame();
        if (!current.getAsBoolean()) return;
        capturing = true;
        if (ordered == null) {
            ordered = new ArrayList<>(slots.values());
            ordered.sort(Comparator.comparingInt((Slot slot) -> slot.entry.order)
                    .thenComparing(slot -> slot.entry.id));
        }
        frame = ordered;
        Object identity = session.get();
        long now = clock.getAsLong();
        for (Slot slot : frame) slot.sample(identity, now, rendering);
    }

    public void inventory(HudTrace trace) {
        for (Slot slot : slots.values()) {
            if (!trace.rows.containsKey(slot.entry.id)) {
                trace.record(slot.entry.id, slot.source, Reading.ABSENT, null, HudTrace.Rule.UNKNOWN, HudTrace.Reason.NO_FRAME);
            }
        }
    }

    /** Inspect the current capture only, including failed and unavailable registrations. */
    public void observe(HudTrace trace, SurvivalLayout rendering) {
        for (Slot slot : capturing ? frame : slots.values()) {
            if (slot.row == null) {
                trace.record(slot.entry.id, slot.source, Reading.ABSENT, Registration.Display.ORIGINAL,
                        HudTrace.Rule.UNKNOWN, slot.failure == null ? HudTrace.Reason.NO_FRAME : slot.failure);
                trace.rows.get(slot.entry.id).requested = slot.effective == null ? null : slot.effective.owner;
            } else {
                trace.provider(slot.source, slot.presented(), slot.effective, slot.display(), rendering.pending(slot.entry.id));
            }
        }
    }

    public void describe(java.util.function.BiConsumer<Entry, Reading> consumer) {
        for (Slot slot : slots.values()) consumer.accept(slot.entry,
                slot.row == null ? Reading.ABSENT : slot.row.reading);
    }

    /** Null means no snapshot for this session, including a failed reader. */
    Reading snapshot(String id) {
        Slot slot = slots.get(id);
        return slot != null && slot.row != null && current.getAsBoolean() ? slot.row.reading : null;
    }

    /** Layout consumes only the already sampled rows, in stable order. */
    public void place(SurvivalLayout.Stack stack, java.util.function.ToIntFunction<ProviderRow> measure) {
        place(stack, measure, java.util.function.UnaryOperator.identity());
    }

    public void place(SurvivalLayout.Stack stack, java.util.function.ToIntFunction<ProviderRow> measure,
                      java.util.function.UnaryOperator<ProviderRow> project) {
        for (Slot slot : frame) {
            if (slot.display() == Registration.Display.BARS) {
                try {
                    slot.projected = project.apply(slot.row);
                    stack.place(slot.projected, measure);
                } catch (RuntimeException | LinkageError failure) {
                    slot.fail("measuring", failure);
                }
            }
        }
    }

    public void draw(java.util.function.Consumer<ProviderRow> render) {
        draw(render, null, layout);
    }

    public void draw(java.util.function.Consumer<ProviderRow> render, HudTrace trace, SurvivalLayout rendering) {
        try {
            for (Slot slot : frame) {
                if (slot.display() != Registration.Display.BARS) continue;
                try {
                    render.accept(slot.presented());
                } catch (RuntimeException | LinkageError failure) {
                    slot.disabled = true;
                    slot.fail("drawing", failure);
                }
            }
        } finally {
            if (trace != null) observe(trace, rendering);
            capturing = false;
            for (Slot slot : frame) if (slot.released) slot.row = slot.projected = null;
        }
    }

    private final class Slot implements Registration {
        final String source;
        final Entry entry;
        final Supplier<Reading> reader;
        ProviderRow row, projected;

        ProviderRow presented() { return projected == null ? row : projected; }
        Display owner = Display.ORIGINAL;
        Object identity;
        final MeterEffects.Clock trail;
        FeedbackTimeline timeline = new FeedbackTimeline();
        boolean released;
        boolean disabled;
        FeedbackPolicy effective;
        HudTrace.Reason failure;
        boolean reported;

        Slot(String source, Entry entry, Supplier<Reading> reader) {
            this.source = source;
            this.entry = entry;
            this.reader = reader;
            trail = layout.effects.new Clock(entry.id);
        }

        void cancel() {
            trail.clear();
            timeline.cancelVisuals();
        }

        private int revision = -1;
        private FeedbackPolicy inherited;

        FeedbackPolicy policy() {
            if (revision != layout.revision()) {
                revision = layout.revision();
                inherited = layout.policy(entry);
                cancel();
            }
            return policies.getOrDefault(entry.id, inherited);
        }

        void bind(Object token) {
            if (identity == token) return;
            trail.clear();
            identity = token;
            timeline = new FeedbackTimeline();
        }

        @Override public Feedback feedback() {
            if (Thread.currentThread() != client || released || disabled) return Feedback.NONE;
            Object token = session.get();
            if (token == null) return Feedback.NONE;
            bind(token);
            return new Feedback() {
                private boolean valid() {
                    return Thread.currentThread() == client && !released && !disabled
                            && identity == token && session.get() == token;
                }

                @Override public boolean confirmedShortage(long sequence) {
                    return valid() && timeline.confirm(sequence, clock.getAsLong(), policy(), layout.effects.preset());
                }

                @Override public boolean request(Effect effect) {
                    return valid() && timeline.request(effect, clock.getAsLong(), policy(), layout.effects.preset());
                }
            };
        }

        void sample(Object token, long now, SurvivalLayout rendering) {
            if (disabled) return;
            try {
                bind(token);
                FeedbackPolicy settings = policy();
                effective = settings;
                if (rendering != layout) effective = rendering.policy(entry);
                owner = effective.owner;
                Reading reading = Objects.requireNonNull(reader.get(), "null HUD reading");
                if (rendering != layout) {
                    FeedbackPolicy preview = effective;
                    row = new FeedbackTimeline().project(new ProviderRow(entry, reading, MeterEffects.Frame.NONE),
                            now, preview, rendering.effects.preset());
                    return;
                }
                Entry.Mode mode = MeterPlan.resolve(entry, reading, layout.presentation.get(entry.id));
                MeterEffects.Frame effects = trail.sample(token, reading,
                        owner == Display.BARS && mode != Entry.Mode.VALUE, reading.recommendTrail, now);
                row = timeline.project(new ProviderRow(entry, reading, effects), now, settings, layout.effects.preset());
            } catch (RuntimeException | LinkageError failure) {
                fail("reading", failure);
            }
        }

        void fail(String operation, Throwable failure) {
            row = projected = null;
            this.failure = disabled ? HudTrace.Reason.DRAW_FAILED : operation.equals("measuring")
                    ? HudTrace.Reason.MEASURE_FAILED : HudTrace.Reason.READ_FAILED;
            cancel();
            if (!reported || disabled) report.accept("Failed " + operation + " " + entry.id + " from " + source, failure);
            reported = true;
        }

        @Override public Result result() { return Result.ACCEPTED; }

        @Override public Display display() {
            return Thread.currentThread() == client && row != null
                    && row.reading.state == Reading.State.AVAILABLE && current.getAsBoolean()
                    ? owner : Display.ORIGINAL;
        }

        @Override public void release() {
            if (Thread.currentThread() != client) throw new IllegalStateException("Release on the client thread");
            if (slots.remove(entry.id, this)) {
                ordered = null;
                layout.groups.forget(entry.id);
            }
            released = true;
            if (!capturing) row = projected = null;
        }
    }
}
