package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Registration.Display;

/** Resolved entry preferences. Presets never overwrite individual choices. */
public final class FeedbackPolicy {
    public enum Preset { NORMAL, REDUCED, OFF }

    public static final FeedbackPolicy DEFAULT = new FeedbackPolicy(Display.BARS, false, true, true, true, 1);
    public static final FeedbackPolicy HIDE_FULL = new FeedbackPolicy(Display.BARS, true, true, true, true, 1);

    public final Display owner;
    public final boolean hideFull;
    final boolean flash;
    final boolean pulse;
    final boolean fade;
    final float intensity;

    public FeedbackPolicy(Display owner, boolean hideFull, boolean flash, boolean pulse, boolean fade, float intensity) {
        if (owner == null || !(intensity >= 0 && intensity <= 1)) throw new IllegalArgumentException();
        this.owner = owner;
        this.hideFull = hideFull;
        this.flash = flash;
        this.pulse = pulse;
        this.fade = fade;
        this.intensity = intensity;
    }
}
