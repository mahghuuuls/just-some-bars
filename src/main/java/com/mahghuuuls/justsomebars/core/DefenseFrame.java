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

    public static String label(double value) {
        if (value == (int) value) return Integer.toString((int) value);
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
