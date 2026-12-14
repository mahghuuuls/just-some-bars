package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.FeedbackPolicy.Preset;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Shared preferences. A clock belongs to one registration or one built-in pool. */
public final class MeterEffects {
    public enum Style { SHRINK, FADE, BOTH }

    public static final class Trail {
        public static final Trail DEFAULT = new Trail(Style.SHRINK, 250, 500, 0xffeeee, 0.8F);
        public static final Trail OFF = new Trail(Style.SHRINK, 0, 1, 0, 0);
        final Style style;
        final int hold, duration, rgb;
        final float opacity;

        public Trail(Style style, int hold, int duration, int rgb, float opacity) {
            if (hold < 0 || duration < 1 || !(opacity >= 0 && opacity <= 1)) throw new IllegalArgumentException();
            this.style = Objects.requireNonNull(style);
            this.hold = hold;
            this.duration = duration;
            this.rgb = rgb & 0xffffff;
            this.opacity = opacity;
        }
    }

    public static final class Frame {
        public static final Frame NONE = new Frame(0, 0, 0, -1, 0);
        public final double edge, marker;
        public final int color, markerRgb;
        public final float opacity;

        private Frame(double edge, int color, float opacity, double marker, int markerRgb) {
            this.edge = edge;
            this.color = color;
            this.opacity = opacity;
            this.marker = marker;
            this.markerRgb = markerRgb;
        }

        public int markerPixel(int width) {
            return marker < 0 ? -1 : Math.min(width - 1, (int) Math.round(width * marker));
        }
    }

    private final Map<String, Trail> overrides = new HashMap<>();
    private final Map<String, Boolean> enabled = new HashMap<>();
    private final Set<String> disabledMarkers = new HashSet<>();
    private Preset preset = Preset.NORMAL;

    public Preset preset() { return preset; }
    void reset() {
        overrides.clear();
        enabled.clear();
        disabledMarkers.clear();
        preset = Preset.NORMAL;
    }

    public void preset(Preset value) { preset = Objects.requireNonNull(value); }

    public boolean trailEnabled(String id, boolean recommended) {
        return enabled.getOrDefault(id, recommended);
    }

    public void trail(String id, Trail choice) {
        configureTrail(id, choice == null ? null : Boolean.valueOf(choice != Trail.OFF), choice);
    }

    public void configureTrail(String id, Boolean use, Trail choice) {
        if (use == null) enabled.remove(id);
        else enabled.put(id, use);
        if (choice == null) overrides.remove(id);
        else overrides.put(id, choice);
    }

    public void marker(String id, boolean enabled) {
        if (enabled) disabledMarkers.remove(id);
        else disabledMarkers.add(id);
    }

    public final class Clock {
        private final String id;
        private Object scope;
        private Reading previous;
        private double start, target;
        private long loss;
        private Trail active;

        public Clock(String id) { this.id = id; }

        public void clear() {
            scope = null;
            previous = null;
            active = null;
        }

        public Frame sample(Object session, Reading r, boolean bar, boolean recommended, long now) {
            if (!bar || session == null || r.range == Reading.Range.NONE) {
                clear();
                return Frame.NONE;
            }
            double marker = Double.isNaN(r.threshold) || disabledMarkers.contains(id)
                    ? -1 : LabelFormat.fraction(r, r.threshold);
            Trail style = trailEnabled(id, recommended) ? overrides.getOrDefault(id, Trail.DEFAULT) : Trail.OFF;
            if (preset == Preset.OFF || style.opacity == 0) {
                clear();
            } else {
                if (scope != session || previous.range != r.range || previous.low != r.low || previous.high != r.high) {
                    clear();
                    scope = session;
                }
                double fill = LabelFormat.fraction(r);
                double old = previous == null ? fill : LabelFormat.fraction(previous);
                previous = r;
                // Evaluate the old edge before changing the target. Healing only covers the
                // existing path, so it cannot lengthen the hold or move the edge outward.
                double edge = active == null ? old : edgeAt(now);
                if (fill < old) {
                    start = Math.max(old, edge);
                    target = fill;
                    loss = now;
                    active = style;
                }
                if (active != null) {
                    double remaining = remaining(now);
                    edge = edgeAt(now);
                    if (remaining > 0 && edge > fill) {
                        float alpha = active.opacity * (preset == Preset.REDUCED ? 0.35F : 1);
                        if (active.style != Style.SHRINK) alpha *= remaining;
                        return new Frame(edge, active.rgb, alpha, marker, r.markerRgb);
                    }
                    active = null;
                }
            }
            return marker < 0 ? Frame.NONE : new Frame(0, 0, 0, marker, r.markerRgb);
        }

        private double remaining(long now) {
            return 1 - Math.min(1, Math.max(0, now - loss - active.hold) / (double) active.duration);
        }

        private double edgeAt(long now) {
            double remaining = remaining(now);
            if (remaining == 0) return target;
            return active.style == Style.FADE ? start : target + (start - target) * remaining;
        }
    }
}
