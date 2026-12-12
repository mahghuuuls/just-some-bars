package com.mahghuuuls.justsomebars.core;

import java.math.BigDecimal;

/** A null slot is absent. A synchronized zero remains a valid rating. */
public final class DefenseFrame {
    public static final DefenseFrame EMPTY = new DefenseFrame(null, null);

    public final Double armor;
    public final Double toughness;

    public DefenseFrame(Double armor, Double toughness) {
        this.armor = armor;
        this.toughness = toughness;
    }

    public boolean isEmpty() {
        return armor == null && toughness == null;
    }

    /** Project only after resolving ownership from the original snapshot. */
    public DefenseFrame visible(boolean alwaysShowArmor, boolean alwaysShowToughness) {
        Double left = visibleValue(armor, alwaysShowArmor);
        Double right = visibleValue(toughness, alwaysShowToughness);
        if (left == null && right == null) return EMPTY;
        if (left == armor && right == toughness) return this;
        return new DefenseFrame(left, right);
    }

    private static Double visibleValue(Double value, boolean alwaysShow) {
        return value != null && (alwaysShow || value > 0) ? value : null;
    }

    public static String label(double value) {
        if (value == (int) value) return Integer.toString((int) value);
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
