package com.mahghuuuls.justsomebars.config;

import com.mahghuuuls.justsomebars.core.BarColors;

import java.util.Map;
import java.util.TreeMap;

/** Positions are percentages of the real display range, independent of bar length and direction. */
public final class ColorStops {
    public static final String DEFAULT = "0=#EB4242,50=#FFCC33,100=#46DB76";
    private final TreeMap<Integer, String> stops = new TreeMap<>();

    public ColorStops(String source) {
        for (String pair : source.split(",", -1)) {
            if (!pair.matches("[0-9]{1,3}=#[a-fA-F0-9]{6}([a-fA-F0-9]{2})?")) throw new IllegalArgumentException();
            int at = Integer.parseInt(pair.substring(0, pair.indexOf('=')));
            if (at > 100 || stops.put(at, pair.substring(pair.indexOf('#'))) != null) {
                throw new IllegalArgumentException();
            }
        }
        if (stops.size() < 2) throw new IllegalArgumentException();
    }

    public int count() { return stops.size(); }
    public int position(int index) { return stops.keySet().toArray(new Integer[0])[index]; }
    public String color(int index) { return stops.get(position(index)); }

    public void set(int index, int at, String hex) {
        int old = position(index);
        if (at < 0 || at > 100 || at != old && stops.containsKey(at)) throw new IllegalArgumentException();
        stops.remove(old);
        stops.put(at, hex);
    }

    public void remove(int index) {
        if (count() > 2) stops.remove(position(index));
    }

    public void add() {
        int best = -1, distance = 0;
        for (int i = 0; i <= 100; i++) {
            Integer left = stops.floorKey(i), right = stops.ceilingKey(i);
            int gap = Math.min(left == null ? 101 : i - left, right == null ? 101 : right - i);
            if (gap > distance) {
                best = i;
                distance = gap;
            }
        }
        if (best >= 0) stops.put(best, "#FFFFFF");
    }

    public BarColors.Ramp ramp(BarColors.Mode mode, boolean stepped) {
        double[] points = new double[count()];
        int[] colors = new int[count()];
        int i = 0;
        for (Map.Entry<Integer, String> stop : stops.entrySet()) {
            points[i] = stop.getKey() / 100.0;
            String digits = stop.getValue().substring(1);
            colors[i++] = (int) Long.parseLong(digits.length() == 6 ? "ff" + digits : digits, 16);
        }
        return new BarColors.Ramp(mode, stepped, points, colors);
    }

    @Override public String toString() {
        StringBuilder result = new StringBuilder();
        stops.forEach((at, hex) -> {
            if (result.length() > 0) result.append(',');
            result.append(at).append('=').append(hex);
        });
        return result.toString();
    }
}
