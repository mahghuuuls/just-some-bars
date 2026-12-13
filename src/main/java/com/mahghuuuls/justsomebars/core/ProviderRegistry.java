package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Hud;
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

    public ProviderRegistry(BooleanSupplier current, Function<String, Double> attributes,
                            BiConsumer<String, Throwable> report) {
        this.current = current;
        this.attributes = attributes;
        this.report = report;
    }

    public void start() {
        install();
    }

    @Override protected Double attributeValue(String name) {
        return attributes.apply(name);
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
        for (Slot slot : frame) slot.row = null;
        frame = Collections.emptyList();
        capturing = false;
    }

    public void capture() {
        clearFrame();
        if (!current.getAsBoolean()) return;
        capturing = true;
        if (ordered == null) {
            ordered = new ArrayList<>(slots.values());
            ordered.sort(Comparator.comparingInt((Slot slot) -> slot.entry.order)
                    .thenComparing(slot -> slot.entry.id));
        }
        frame = ordered;
        for (Slot slot : frame) slot.sample();
    }

    /** Null means no snapshot for this session, including a failed reader. */
    Reading snapshot(String id) {
        Slot slot = slots.get(id);
        return slot != null && slot.row != null && current.getAsBoolean() ? slot.row.reading : null;
    }

    public void draw(java.util.function.Consumer<ProviderRow> render) {
        try {
            for (Slot slot : frame) {
                if (slot.display() != Registration.Display.BARS) continue;
                try {
                    render.accept(slot.row);
                } catch (RuntimeException | LinkageError failure) {
                    slot.disabled = true;
                    slot.fail("drawing", failure);
                }
            }
        } finally {
            capturing = false;
            for (Slot slot : frame) if (slot.released) slot.row = null;
        }
    }

    private final class Slot implements Registration {
        final String source;
        final Entry entry;
        final Supplier<Reading> reader;
        ProviderRow row;
        boolean released;
        boolean disabled;
        boolean reported;

        Slot(String source, Entry entry, Supplier<Reading> reader) {
            this.source = source;
            this.entry = entry;
            this.reader = reader;
        }

        void sample() {
            if (disabled) return;
            try {
                Reading reading = Objects.requireNonNull(reader.get(), "null HUD reading");
                row = new ProviderRow(entry, reading);
            } catch (RuntimeException | LinkageError failure) {
                fail("reading", failure);
            }
        }

        void fail(String operation, Throwable failure) {
            row = null;
            if (!reported || disabled) report.accept("Failed " + operation + " " + entry.id + " from " + source, failure);
            reported = true;
        }

        @Override public Result result() { return Result.ACCEPTED; }

        @Override public Display display() {
            return Thread.currentThread() == client && row != null
                    && row.reading.state == Reading.State.AVAILABLE && current.getAsBoolean()
                    ? Display.BARS : Display.ORIGINAL;
        }

        @Override public void release() {
            if (Thread.currentThread() != client) throw new IllegalStateException("Release on the client thread");
            if (slots.remove(entry.id, this)) ordered = null;
            released = true;
            if (!capturing) row = null;
        }
    }
}
