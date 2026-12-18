package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Persistent choices live outside the frame. Presence and reservations never mutate them. */
public final class SurvivalLayout {
    public enum Spacing { AUTOMATIC, FIXED, COMPACT }
    public static final String AIR = "justsomebars:air";
    public static final String MOUNT = "justsomebars:mount_health";
    public static final String HUNGER = "justsomebars:hunger";
    public HealthFrame.Bonus bonus = HealthFrame.Bonus.BESIDE;
    public final MeterEffects effects = new MeterEffects();
    public final StyleBook styles = new StyleBook();
    public final Presentation presentation = new Presentation();
    public XpLevel xp = XpLevel.DEFAULT;
    public HudGroups groups = new HudGroups();
    private final Map<String, Display> owners = new HashMap<>();
    private final Map<String, Boolean> hideFull = new HashMap<>();
    private final Map<String, FeedbackPolicy> feedback = new HashMap<>();
    private final Set<String> always = new java.util.HashSet<>();
    private Set<String> known;
    public final java.util.Set<String> selections = new java.util.TreeSet<>();
    private int revision;
    private Stack active;

    public void resetPreferences() {
        revision++;
        known = null;
        selections.clear();
        groups = new HudGroups();
        owners.clear();
        hideFull.clear();
        always.clear();
        feedback.clear();
        effects.reset();
        overrides.clear();
        presentation.reset();
        xp = XpLevel.DEFAULT;
        styles.resetPreferences();
        spacing = Spacing.AUTOMATIC;
        bonus = HealthFrame.Bonus.BESIDE;
        hunger = air = Display.BARS;
    }

    public int revision() { return revision; }
    public void lock(Set<String> existing) { known = new java.util.HashSet<>(existing); }
    public boolean pending(String id) {
        return known != null && (MOUNT.equals(id) || !id.startsWith("justsomebars:")) && !known.contains(id);
    }

    public void setOwner(String id, Display display) { owners.put(id, display); }
    public Display owner(String id, Display fallback) {
        Display chosen = owners.getOrDefault(id, fallback);
        if (!pending(id)) return chosen;
        // A pre-mount lock must not take away the rider's only health indicator.
        return MOUNT.equals(id) && chosen != Display.HIDDEN ? Display.ORIGINAL : Display.HIDDEN;
    }
    public void hideFull(String id, boolean hide) { hideFull.put(id, hide); }

    public void always(String id, boolean value) {
        if (value) always.add(id);
        else always.remove(id);
    }

    public boolean always(String id) { return always.contains(id); }

    public void feedback(String id, FeedbackPolicy choice) { feedback.put(id, choice); }

    public FeedbackPolicy policy(Entry entry) {
        FeedbackPolicy f = feedback.getOrDefault(entry.id, FeedbackPolicy.DEFAULT);
        return new FeedbackPolicy(owner(entry.id, Display.BARS), hideFull.getOrDefault(entry.id, entry.hideWhenFull),
                f.flash, f.pulse, f.fade, f.intensity);
    }

    public Stack active() { return active; }
    public void clearFrame() { active = null; }

    private final Map<String, Spacing> overrides = new HashMap<>();
    private Spacing spacing = Spacing.AUTOMATIC;
    private Display hunger = Display.BARS;
    private Display air = Display.BARS;

    public void spacing(Spacing choice) { spacing = Objects.requireNonNull(choice); }
    public void spacing(String id, Spacing choice) {
        if (choice == null) overrides.remove(id);
        else overrides.put(id, choice);
    }

    /** Cycle visible rows and eligible alternate previews without selecting an unavailable intermediate row. */
    public String nextRow(java.util.List<String> visible, String selected, boolean foodClaimed) {
        java.util.List<String> rows = new java.util.ArrayList<>(visible);
        rows.remove(HUNGER);
        rows.remove(MOUNT);
        if (!foodClaimed && hunger == Display.BARS) rows.add(HUNGER);
        if (owner(MOUNT, Display.BARS) == Display.BARS) rows.add(MOUNT);
        return rows.isEmpty() ? selected : rows.get((rows.indexOf(selected) + 1) % rows.size());
    }

    public void hunger(Display choice) { hunger = Objects.requireNonNull(choice); }
    public void air(Display choice) { air = Objects.requireNonNull(choice); }

    public Spacing spacingFor(String id) { return overrides.getOrDefault(id, spacing); }

    public boolean reserves(String id, boolean recommendation) {
        switch (spacingFor(id)) {
            case FIXED: return true;
            case COMPACT: return false;
            default: return recommendation;
        }
    }

    public Stack begin(int base, String jafs, boolean signal, Integer food, Integer breath) {
        active = new Stack(base, jafs, signal, food, breath);
        return active;
    }

    /** Coordinates are heights measured up from the bottom, using Forge's nine-pixel baseline. */
    public final class Stack {
        public final Display foodOwner;
        public final Display airOwner;
        public final int food;
        public final int breath;
        private final boolean jafsPresent;
        private final int base;
        public final HudGroups.Frame frame = groups.new Frame();
        private boolean drawFood;
        private Reading mount;
        private int mountWidth;
        private int left;
        private int right;
        private boolean reuseFood;
        private boolean started;

        private Stack(int base, String jafs, boolean signal, Integer food, Integer breath) {
            this.base = base;
            jafsPresent = jafs != null;
            this.food = food == null ? 0 : Math.max(0, Math.min(20, food));
            this.breath = breath == null ? 300 : Math.max(0, Math.min(300, breath));
            foodOwner = signal || jafsPresent ? Display.HIDDEN : available(hunger, food);
            airOwner = available(air, breath);
        }

        private Display available(Display choice, Integer reading) {
            return choice == Display.BARS && reading == null ? Display.ORIGINAL : choice;
        }

        public Reading mount() { return mount; }

        public boolean acceptMount(Reading value, int width) {
            if (started || mount != null || drawFood || width <= 0 || value == null
                    || value.state != Reading.State.AVAILABLE || value.range != Reading.Range.MAXIMUM) return false;
            mount = value;
            mountWidth = width;
            return true;
        }

    public boolean started() { return started; }

        private String sampleId;
        public boolean sample(String id) { return id.equals(sampleId); }

        public boolean previewMount(Reading sample, java.util.function.IntSupplier measure) {
            if (started || mount != null || owner(MOUNT, Display.BARS) != Display.BARS) return false;
            int width = measure.getAsInt();
            if (width <= 0) return false;
            boolean hadFood = drawFood;
            drawFood = false;
            if (!acceptMount(sample, width)) {
                drawFood = hadFood;
                return false;
            }
            sampleId = MOUNT;
            return true;
        }

        public void previewFood() {
            if (started || foodOwner != Display.BARS || mount == null) return;
            mount = null;
            drawFood = true;
            sampleId = HUNGER;
        }

        public void foodPass(boolean canceled, int height) {
            if (mount != null || started) return;
            // JAFS cancels FOOD and reserves the vanilla ten pixels for air. Recheck at start.
            reuseFood = jafsPresent && canceled && height == base + 10;
            drawFood = !canceled && foodOwner == Display.BARS;
        }

        public boolean start(int leftHeight, int rightHeight, java.util.function.Supplier<Integer> foodWidth) {
            if (started) return false;
            started = true;
            left = leftHeight;
            right = reuseFood && rightHeight == base + 10 ? base : rightHeight;
            if (mount != null) addRight(MOUNT, Integer.MIN_VALUE, mountWidth);
            else if (drawFood) addRight(HUNGER, Integer.MIN_VALUE, foodWidth.get());
            return true;
        }

        private void addRight(String id, int priority, Integer width) {
            if (width == null) return;
            Presentation.Spec spec = presentation.get(id);
            frame.add(id, Entry.Side.RIGHT, priority, width, spec.height, spec.gap);
        }

        void place(ProviderRow row, java.util.function.ToIntFunction<ProviderRow> measure) {
            Entry entry = row.entry;
            if (row.reading.state != Reading.State.AVAILABLE) return;
            if (row.opacity <= 0 && !reserves(entry.id, entry.reserveWhenHidden)) return;
            Presentation.Spec spec = presentation.get(entry.id);
            frame.add(entry.id, entry.side, entry.order, measure.applyAsInt(row), spec.height, spec.gap);
        }

        public boolean suppressAir(boolean underwater) {
            // Hidden must suppress vanilla even if the reader was disabled by a previous fault.
            return airOwner == Display.HIDDEN || (airOwner == Display.BARS && (breath < 300 || underwater || always(AIR)));
        }

        public void airPass(java.util.function.Supplier<Integer> airWidth) {
            if (airOwner != Display.BARS || (breath == 300 && !always(AIR) && !reserves(AIR, false))) return;
            addRight(AIR, Integer.MAX_VALUE, airWidth.get());
        }

        public void finish(int width, int height) {
            frame.place(width, height, left, right);
        }
    }
}
