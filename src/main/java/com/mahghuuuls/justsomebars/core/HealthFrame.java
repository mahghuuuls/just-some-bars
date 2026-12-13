package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;

/** One decision shared by Forge suppression and the final overlay pass. */
public final class HealthFrame {
    public enum Bonus { BESIDE, SEPARATE, OVERLAY, HIDDEN }
    public enum Owner { ORIGINAL, BARS, HIDDEN }

    public static final HealthFrame ORIGINAL = new HealthFrame(Owner.ORIGINAL, 0, 0, 0);
    private static final HealthFrame HIDDEN = new HealthFrame(Owner.HIDDEN, 0, 0, 0);

    public final Owner owner;
    public final float current;
    private final float maximum;

    public final float absorption;

    private HealthFrame(Owner owner, float current, float maximum, float absorption) {
        this.absorption = absorption;
        this.owner = owner;
        this.current = current;
        this.maximum = maximum;
    }

    public static HealthFrame capture(Owner owner, float health, float maximum, float absorption) {
        if (owner == Owner.HIDDEN) return HIDDEN;
        if (owner != Owner.BARS || !Float.isFinite(absorption) || absorption < 0 || !Float.isFinite(health)
                || !Float.isFinite(maximum) || maximum <= 0) {
            return ORIGINAL;
        }
        return new HealthFrame(owner, Math.max(0, health), maximum, absorption);
    }

    public Reading reading() {
        if (owner != Owner.BARS) return Reading.ABSENT;
        // Keep the decimal precision of the source floats when widening to the public double API.
        return Reading.resource(decimal(current), decimal(maximum));
    }

    public Reading bonus() {
        // Maximum health is a visual reference only. Absorption has no known capacity.
        return owner == Owner.BARS ? Reading.scaled(decimal(absorption), 0, decimal(maximum)) : Reading.ABSENT;
    }

    public Bonus effective(Bonus choice, boolean numeric) {
        if (owner != Owner.BARS || absorption == 0) return Bonus.HIDDEN;
        return numeric && choice == Bonus.OVERLAY ? Bonus.BESIDE : choice;
    }

    private static double decimal(float value) {
        return value == (int) value ? value : Double.parseDouble(Float.toString(value));
    }
}
