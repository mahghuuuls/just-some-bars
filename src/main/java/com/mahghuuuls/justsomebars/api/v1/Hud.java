package com.mahghuuuls.justsomebars.api.v1;

import com.mahghuuuls.justsomebars.api.JustSomeBars;

import java.util.function.Supplier;

/** Register on the client thread at post-init or later. Do not retain player references in readers. */
public abstract class Hud {
    private static volatile Hud active;

    /** Reserved for the HUD implementation during client initialization. */
    protected final void install() {
        if (active != null) throw new IllegalStateException("Already initialized");
        active = this;
    }

    /** Source identifies the registering mod in diagnostics. Readers run once per eligible pass. */
    public static Registration register(int generation, String source, Entry entry, Supplier<Reading> reader) {
        if (generation != JustSomeBars.generation()) return rejected(Registration.Result.INCOMPATIBLE);
        if (active == null) return rejected(Registration.Result.NOT_READY);
        return active.accept(source, entry, reader);
    }

    /** Register a named texture for this client launch without providing a resource reader. */
    public static Registration.Result registerStyle(int generation, String source, Style style) {
        if (generation != JustSomeBars.generation()) return Registration.Result.INCOMPATIBLE;
        return active == null ? Registration.Result.NOT_READY : active.acceptStyle(source, style);
    }

    protected Registration.Result acceptStyle(String source, Style style) {
        return Registration.Result.INCOMPATIBLE;
    }

    /** Use the current player's effective attribute value without a display range. */
    public static Registration attribute(int generation, String source, Entry entry, String name) {
        return attribute(generation, source, entry, name, null, null);
    }

    /** Optional display bounds are independent of the attribute's gameplay limits. */
    public static Registration attribute(int generation, String source, Entry entry, String name,
                                         Double low, Double high) {
        if (generation != JustSomeBars.generation()) return rejected(Registration.Result.INCOMPATIBLE);
        if (active == null) return rejected(Registration.Result.NOT_READY);
        if (name == null || name.trim().isEmpty() || (low == null) != (high == null)
                || (low != null && (!(low < high) || !Double.isFinite(high - low)))) {
            return rejected(Registration.Result.INVALID);
        }
        return active.accept(source, entry, () -> {
            Double value = active.attributeValue(name);
            if (value == null) return Reading.ABSENT;
            return low == null ? Reading.number(value) : Reading.scaled(value, low, high);
        });
    }

    /** Optional, client-thread food handoff. Hold the claim while replacing vanilla food.
     * This never registers a second food display or edits a player preference. */
    public static FoodClaim claimFood(int generation, String source) {
        if (generation != JustSomeBars.generation() || active == null || source == null
                || source.trim().isEmpty()) return FoodClaim.REJECTED;
        return active.acquireFood(source);
    }

    protected FoodClaim acquireFood(String source) { return FoodClaim.REJECTED; }

    protected abstract Double attributeValue(String name);
    protected abstract Registration accept(String source, Entry entry, Supplier<Reading> reader);

    protected static Registration rejected(Registration.Result result) {
        return new Registration() {
            public Result result() { return result; }
            public Display display() { return Display.ORIGINAL; }
            public void release() {}
        };
    }
}
