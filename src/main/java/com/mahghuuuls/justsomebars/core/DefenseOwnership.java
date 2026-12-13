package com.mahghuuuls.justsomebars.core;

/** One decision per frame shared by Forge and the optional Potion Core draw hooks. */
public final class DefenseOwnership {
    public enum Shield { INHERIT, BARS, HIDDEN, ORIGINAL }
    public static final DefenseOwnership NATIVE = new DefenseOwnership(false, false, false, false, false);
    public final boolean replaceArmor;
    public final boolean suppressShield;
    public final boolean suppressToughness;
    public final boolean drawShield;
    public final boolean missingAnchor;

    private DefenseOwnership(boolean armor, boolean shield, boolean toughness, boolean draw, boolean missing) {
        replaceArmor = armor;
        suppressShield = shield;
        suppressToughness = toughness;
        drawShield = draw;
        missingAnchor = missing;
    }

    public static DefenseOwnership resolve(boolean replaceArmor, boolean customToughness,
                                           Shield requested, boolean potionCore, boolean verified) {
        return resolve(replaceArmor, customToughness, requested, potionCore, verified, true);
    }

    public static DefenseOwnership resolve(boolean replaceArmor, boolean customToughness,
                                           Shield requested, boolean potionCore, boolean verified, boolean hasShield) {
        if (potionCore && !verified) return NATIVE;
        boolean bars = requested == Shield.BARS || (requested == Shield.INHERIT && replaceArmor);
        if (potionCore && bars && !hasShield) {
            // A native shield needs its armor backing. Numeric toughness is independent.
            return new DefenseOwnership(false, false, customToughness, false, false);
        }
        return new DefenseOwnership(replaceArmor, potionCore && (bars || requested == Shield.HIDDEN),
                potionCore && customToughness, potionCore && bars,
                potionCore && replaceArmor && requested == Shield.ORIGINAL);
    }

    public DefenseFrame project(DefenseFrame raw) {
        return owned(raw).visible(false, false);
    }

    public DefenseFrame project(DefenseFrame raw, SurvivalLayout layout) {
        return owned(raw).placed(layout);
    }

    private DefenseFrame owned(DefenseFrame raw) {
        if (this == NATIVE) return DefenseFrame.EMPTY;
        return new DefenseFrame(replaceArmor ? raw.armor : null, raw.toughness,
                drawShield ? raw.shielding : null);
    }
}
