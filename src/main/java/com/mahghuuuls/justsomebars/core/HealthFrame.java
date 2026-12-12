package com.mahghuuuls.justsomebars.core;

/** One decision shared by Forge suppression and the final overlay pass. */
public final class HealthFrame {
    public enum Owner { ORIGINAL, BARS, HIDDEN }

    public static final HealthFrame ORIGINAL = new HealthFrame(Owner.ORIGINAL, 0, 0);
    private static final HealthFrame HIDDEN = new HealthFrame(Owner.HIDDEN, 0, 0);

    public final Owner owner;
    public final float current;
    private final float maximum;

    private HealthFrame(Owner owner, float current, float maximum) {
        this.owner = owner;
        this.current = current;
        this.maximum = maximum;
    }

    public static HealthFrame capture(Owner owner, float health, float maximum, float absorption) {
        if (owner == Owner.HIDDEN) return HIDDEN;
        // Vanilla draws absorption in the same pass. Keep both until the bonus has a renderer.
        if (owner != Owner.BARS || absorption != 0 || !Float.isFinite(health)
                || !Float.isFinite(maximum) || maximum <= 0) {
            return ORIGINAL;
        }
        return new HealthFrame(owner, Math.max(0, health), maximum);
    }

    public int fillWidth(int width) {
        if (owner != Owner.BARS || width <= 0) return 0;
        return Math.round(width * Math.min(1.0F, current / maximum));
    }
}
