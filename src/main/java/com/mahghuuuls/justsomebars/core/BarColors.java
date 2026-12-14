package com.mahghuuuls.justsomebars.core;

import java.util.Objects;

/** Independent ARGB layers. Unset fill and background inherit the resource's own colors. */
public final class BarColors {
    public enum Mode { SOLID, FIXED, STRETCHED, DYNAMIC }
    public static final BarColors DEFAULT = new BarColors(null, null, 0xffffffff, 0xffffffff);

    public final Ramp fill;
    public final Integer background;
    public final int frame, text;

    public BarColors(Ramp fill, Integer background, int frame, int text) {
        this.fill = fill;
        this.background = background;
        this.frame = frame;
        this.text = text;
    }

    public static final class Ramp {
        public final Mode mode;
        private final boolean stepped;
        private final double[] stops;
        private final int[] colors;

        public static Ramp solid(int argb) {
            return new Ramp(Mode.SOLID, false, new double[]{0}, new int[]{argb});
        }

        public static Ramp spatial(double[] stops, int[] colors) {
            return new Ramp(Mode.FIXED, false, stops, colors);
        }

        public Ramp(Mode mode, boolean stepped, double[] stops, int[] colors) {
            this.mode = Objects.requireNonNull(mode);
            this.stepped = stepped;
            this.stops = stops.clone();
            this.colors = colors.clone();
            if (stops.length != colors.length || (mode == Mode.SOLID ? stops.length != 1 : stops.length < 2)) {
                throw new IllegalArgumentException("Expected matching color stops");
            }
            double previous = -1;
            for (double stop : this.stops) {
                if (!(stop >= 0 && stop <= 1 && stop > previous)) throw new IllegalArgumentException("Invalid color stop");
                previous = stop;
            }
        }

        /** The first and final columns sample the ends of the selected span. */
        public int sample(int column, int width, int filled, double fraction) {
            if (mode == Mode.SOLID) return colors[0];
            int span = mode == Mode.STRETCHED ? filled : width;
            double at = mode == Mode.DYNAMIC ? fraction : column / (double) Math.max(1, span - 1);
            if (at <= stops[0]) return colors[0];
            for (int i = 1; i < stops.length; i++) {
                if (at >= stops[i]) continue;
                if (stepped) return colors[i - 1];
                double t = (at - stops[i - 1]) / (stops[i] - stops[i - 1]);
                int result = 0;
                for (int shift = 0; shift <= 24; shift += 8) {
                    int a = colors[i - 1] >>> shift & 255;
                    int b = colors[i] >>> shift & 255;
                    // Round in channel precision so decimal midpoints such as 35% between 20% and 50%
                    // do not land one alpha level low due to double subtraction.
                    result |= Math.round((float) (a + (b - a) * t)) << shift;
                }
                return result;
            }
            return colors[colors.length - 1];
        }
    }
}
