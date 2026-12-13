package com.mahghuuuls.justsomebars.api.v1;

/** Immutable client snapshot. Only AVAILABLE has a value. Ranges never modify gameplay. */
public final class Reading {
    public enum State { PENDING, ABSENT, AVAILABLE }
    public enum Range { NONE, DISPLAY, MAXIMUM }

    public static final Reading PENDING = new Reading(State.PENDING, 0, Range.NONE, 0, 0);
    public static final Reading ABSENT = new Reading(State.ABSENT, 0, Range.NONE, 0, 0);

    public final State state;
    public final double value;
    public final Range range;
    public final double low;
    public final double high;

    /** NaN means no marker. Only finite thresholds inside the current display range are retained. */
    public final double threshold;
    public final int markerRgb;
    public final boolean recommendTrail;

    /** Replace the optional marker. A fresh unmarked reading withdraws it. */
    public Reading withThreshold(double position, int rgb) {
        if (range == Range.NONE) return this;
        return new Reading(state, value, range, low, high, position, rgb, recommendTrail);
    }

    /** Opt a loss-bearing pool into damage trails. Repeat on each applicable snapshot. */
    public Reading withDamageTrail() {
        if (range == Range.NONE) return this;
        return new Reading(state, value, range, low, high, threshold, markerRgb, true);
    }

    private Reading(State state, double value, Range range, double low, double high) {
        this(state, value, range, low, high, Double.NaN, 0xffffff, false);
    }

    private Reading(State state, double value, Range range, double low, double high,
                    double position, int rgb, boolean trail) {
        threshold = position >= low && position <= high ? position : Double.NaN;
        markerRgb = rgb & 0xffffff;
        recommendTrail = trail;
        if (!Double.isFinite(value) || !Double.isFinite(low) || !Double.isFinite(high)
                || (range != Range.NONE && (!(low < high) || !Double.isFinite(high - low)))) {
            throw new IllegalArgumentException("Expected finite value and increasing finite bounds");
        }
        this.state = state;
        this.value = value;
        this.range = range;
        this.low = low;
        this.high = high;
    }

    public static Reading number(double value) {
        return new Reading(State.AVAILABLE, value, Range.NONE, 0, 0);
    }

    public static Reading resource(double current, double maximum) {
        return new Reading(State.AVAILABLE, current, Range.MAXIMUM, 0, maximum);
    }

    public static Reading scaled(double value, double low, double high) {
        return new Reading(State.AVAILABLE, value, Range.DISPLAY, low, high);
    }
}
