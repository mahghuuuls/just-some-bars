package com.mahghuuuls.justsomebars.api.v1;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Immutable recommendations. The HUD owns placement and player overrides. */
public final class Entry {
    public enum Mode { VALUE, BAR, INSIDE, BESIDE, SEGMENTED }
    public enum Side { LEFT, RIGHT }

    public final String id;
    public final String label;
    /** Namespaced standalone texture path, or null for no icon. */
    public final String icon;
    public final Set<Mode> modes;
    public final Mode preferred;
    public final Side side;
    /** Lower numbers appear closer to the hotbar. */
    public final int order;
    public final int rgb;
    public final int segments;
    /** Recommend temporary hiding at a true maximum, retaining display ownership. */
    public final boolean hideWhenFull;
    /** Automatic spacing recommendation, only while available and temporarily invisible. */
    public final boolean reserveWhenHidden;

    public Entry(String id, String label, String icon, Set<Mode> modes, Mode preferred,
                 Side side, int order, int rgb, int segments) {
        this(id, label, icon, modes, preferred, side, order, rgb, segments, false);
    }

    public Entry(String id, String label, String icon, Set<Mode> modes, Mode preferred,
                 Side side, int order, int rgb, int segments, boolean hideWhenFull) {
        this(id, label, icon, modes, preferred, side, order, rgb, segments, hideWhenFull, true);
    }

    public Entry(String id, String label, String icon, Set<Mode> modes, Mode preferred,
                 Side side, int order, int rgb, int segments, boolean hideWhenFull, boolean reserveWhenHidden) {
        this.reserveWhenHidden = reserveWhenHidden;
        this.hideWhenFull = hideWhenFull;
        this.id = id;
        this.label = label;
        this.icon = icon;
        this.modes = modes == null || modes.isEmpty() ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(modes));
        this.preferred = preferred;
        this.side = side;
        this.order = order;
        this.rgb = rgb;
        this.segments = segments;
    }
}
