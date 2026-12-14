package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Persistent choices live outside the frame. Presence and reservations never mutate them. */
public final class SurvivalLayout {
    public enum Spacing { AUTOMATIC, FIXED, COMPACT }
    public static final String AIR = "justsomebars:air";
    public static final String HUNGER = "justsomebars:hunger";
    public HealthFrame.Bonus bonus = HealthFrame.Bonus.BESIDE;
    public final MeterEffects effects = new MeterEffects();
    public final StyleBook styles = new StyleBook();
    public final Presentation presentation = new Presentation();
    public static final int NONE = -1;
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

    public boolean reserves(String id, boolean recommendation) {
        switch (overrides.getOrDefault(id, spacing)) {
            case FIXED: return true;
            case COMPACT: return false;
            default: return recommendation;
        }
    }

    public static boolean knownFoodReservation(String version) {
        return "1.2.0".equals(version);
    }

    public Stack begin(int base, String jafs, boolean signal, Integer food, Integer breath) {
        return new Stack(base, jafs, signal, food, breath);
    }

    /** Coordinates are heights measured up from the bottom, using Forge's nine-pixel baseline. */
    public final class Stack {
        public final Display foodOwner;
        public final Display airOwner;
        public final int food;
        public final int breath;
        private final boolean legacyFood;
        private final int base;
        private final Map<String, Integer> positions = new HashMap<>();
        private int left;
        private int right;
        private int foodHeight = NONE;
        private int airHeight = NONE;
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
            if (!canceled && foodOwner == Display.BARS) foodHeight = height;
        }

        public boolean start(int leftHeight, int rightHeight) {
            if (started) return false;
            started = true;
            left = leftHeight;
            right = reuseFood && rightHeight == base + 10 ? base : rightHeight;
            if (foodHeight != NONE) right = Math.max(right, foodHeight + presentation.get(HUNGER).step());
            return true;
        }

        void place(ProviderRow row) {
            Entry entry = row.entry;
            if (row.reading.state != Reading.State.AVAILABLE) return;
            if (row.opacity <= 0 && !reserves(entry.id, entry.reserveWhenHidden)) return;
            if (entry.side == Entry.Side.LEFT) {
                positions.put(entry.id, left);
                left += presentation.get(entry.id).step();
            } else {
                positions.put(entry.id, right);
                right += presentation.get(entry.id).step();
            }
        }

        public boolean suppressAir(boolean underwater) {
            // Hidden must suppress vanilla even if the reader was disabled by a previous fault.
            return airOwner == Display.HIDDEN || (airOwner == Display.BARS && (breath < 300 || underwater));
        }

        public void airPass() {
            if (airOwner != Display.BARS || (breath == 300 && !reserves(AIR, false))) return;
            if (breath < 300) airHeight = right;
            right += presentation.get(AIR).step();
        }

        public int foodHeight() { return foodHeight; }
        public int airHeight() { return airHeight; }
        public int height(String id) { return positions.getOrDefault(id, NONE); }
        public int leftHeight() { return left; }
        public int rightHeight() { return right; }
    }
}
