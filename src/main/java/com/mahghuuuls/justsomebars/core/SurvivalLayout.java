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
    public static final String HUNGER = "justsomebars:hunger";
    public HealthFrame.Bonus bonus = HealthFrame.Bonus.BESIDE;
    public final MeterEffects effects = new MeterEffects();
    public final StyleBook styles = new StyleBook();
    public final Presentation presentation = new Presentation();
    public HudGroups groups = new HudGroups();
    private final Map<String, Display> owners = new HashMap<>();
    private final Map<String, Boolean> hideFull = new HashMap<>();
    private final Map<String, FeedbackPolicy> feedback = new HashMap<>();
    private final Set<String> always = new java.util.HashSet<>();
    private Set<String> known;
    private int revision;
    private Stack active;

    public void resetPreferences() {
        revision++;
        known = null;
        groups = new HudGroups();
        owners.clear();
        hideFull.clear();
        always.clear();
        feedback.clear();
        effects.reset();
        overrides.clear();
        presentation.reset();
        styles.resetPreferences();
        spacing = Spacing.AUTOMATIC;
        bonus = HealthFrame.Bonus.BESIDE;
        hunger = air = Display.BARS;
    }

    public int revision() { return revision; }
    public void lock(Set<String> existing) { known = new java.util.HashSet<>(existing); }
    public boolean pending(String id) {
        return known != null && !id.startsWith("justsomebars:") && !known.contains(id);
    }

    public void setOwner(String id, Display display) { owners.put(id, display); }
    public Display owner(String id, Display fallback) {
        return pending(id) ? Display.HIDDEN : owners.getOrDefault(id, fallback);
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

    public static boolean knownFoodReservation(String version) {
        return "1.2.0".equals(version);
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
        private final boolean legacyFood;
        private final int base;
        public final HudGroups.Frame frame = groups.new Frame();
        private boolean drawFood;
        private int left;
        private int right;
        private boolean reuseFood;
        private boolean started;

        private Stack(int base, String jafs, boolean signal, Integer food, Integer breath) {
            this.base = base;
            legacyFood = knownFoodReservation(jafs);
            this.food = food == null ? 0 : Math.max(0, Math.min(20, food));
            this.breath = breath == null ? 300 : Math.max(0, Math.min(300, breath));
            foodOwner = signal || jafs != null ? Display.HIDDEN : available(hunger, food);
            airOwner = available(air, breath);
        }

        private Display available(Display choice, Integer reading) {
            return choice == Display.BARS && reading == null ? Display.ORIGINAL : choice;
        }

        public void foodPass(boolean canceled, int height) {
            // JAFS 1.2.0 cancels FOOD at HIGHEST and leaves a ten-pixel placeholder for bubbles.
            reuseFood = legacyFood && canceled && height == base + 10;
            drawFood = !canceled && foodOwner == Display.BARS;
        }

        public boolean start(int leftHeight, int rightHeight, java.util.function.Supplier<Integer> foodWidth) {
            if (started) return false;
            started = true;
            left = leftHeight;
            right = reuseFood && rightHeight == base + 10 ? base : rightHeight;
            if (drawFood) addRight(HUNGER, Integer.MIN_VALUE, foodWidth.get());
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
