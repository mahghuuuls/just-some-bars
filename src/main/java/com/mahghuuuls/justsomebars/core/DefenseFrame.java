package com.mahghuuuls.justsomebars.core;

import java.math.BigDecimal;

/** A null slot is absent. A synchronized zero remains a valid rating. */
public final class DefenseFrame {
    public static final DefenseFrame EMPTY = new DefenseFrame(null, null);

    public final Double armor;
    public final Double toughness;
    public final Double shielding;

    public DefenseFrame(Double armor, Double toughness) {
        this(armor, toughness, null);
    }

    public DefenseFrame(Double armor, Double toughness, Double shielding) {
        this.armor = armor;
        this.toughness = toughness;
        this.shielding = shielding;
    }

    public boolean isEmpty() {
        return armor == null && toughness == null && shielding == null;
    }

    /** Project only after resolving ownership from the original snapshot. */
    public DefenseFrame visible(boolean alwaysShowArmor, boolean alwaysShowToughness) {
        return visible(alwaysShowArmor, alwaysShowToughness, false);
    }

    public DefenseFrame visible(boolean alwaysShowArmor, boolean alwaysShowToughness, boolean alwaysShowShield) {
        Double left = visibleValue(armor, alwaysShowArmor);
        Double right = visibleValue(toughness, alwaysShowToughness);
        Double shield = visibleValue(shielding, alwaysShowShield);
        if (left == null && right == null && shield == null) return EMPTY;
        if (left == armor && right == toughness && shield == shielding) return this;
        return new DefenseFrame(left, right, shield);
    }

    private static Double visibleValue(Double value, boolean alwaysShow) {
        return value != null && (alwaysShow || value > 0) ? value : null;
    }

    public static String label(double value) {
        if (value == (int) value) return Integer.toString((int) value);
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
