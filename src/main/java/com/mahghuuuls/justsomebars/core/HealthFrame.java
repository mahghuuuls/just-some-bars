package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;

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

    public Reading reading() {
        if (owner != Owner.BARS) return Reading.ABSENT;
        // Keep the decimal precision of the source floats when widening to the public double API.
        return Reading.resource(decimal(current), decimal(maximum));
    }

    private static double decimal(float value) {
        return value == (int) value ? value : Double.parseDouble(Float.toString(value));
    }
}
