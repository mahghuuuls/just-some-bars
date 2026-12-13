package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Feedback.Effect;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.core.FeedbackPolicy.Preset;

/** Per-registration, per-session state. All times are monotonic milliseconds. */
final class FeedbackTimeline {
    private static final long FLASH_MS = 300;
    private static final long INTERVAL_MS = 750;
    private static final long PULSE_MS = 600;
    private static final long FADE_MS = 300;
    private long lastSequence = -1;
    private long lastStart;
    private boolean started;
    private boolean revealing;
    private Effect cosmetic;
    private long requested;
    private boolean wasVisible;
    private boolean fading;
    private long fadeStart;

    boolean confirm(long sequence, long now, FeedbackPolicy policy, Preset preset) {
        if (sequence <= lastSequence) return false;
        // Never defer a suppressed attempt. Replays stay consumed after the visual interval.
        lastSequence = sequence;
        if (enabled(Effect.FLASH, policy, preset) && (!started || now - lastStart >= INTERVAL_MS)) {
            lastStart = now;
            started = true;
            revealing = true;
        }
        return true;
    }

    boolean request(Effect effect, long now, FeedbackPolicy policy, Preset preset) {
        if (!enabled(effect, policy, preset)) return false;
        cosmetic = effect;
        requested = now;
        return true;
    }

    private static boolean enabled(Effect effect, FeedbackPolicy policy, Preset preset) {
        if (effect == null || preset == Preset.OFF || policy.owner != Display.BARS || policy.intensity == 0) {
            return false;
        }
        switch (effect) {
            case FLASH: return policy.flash;
            case PULSE: return policy.pulse;
            default: return policy.fade;
        }
    }

    private static long durationOf(Effect effect) {
        switch (effect) {
            case PULSE: return PULSE_MS;
            case FADE: return FADE_MS;
            default: return FLASH_MS;
        }
    }

    void cancelVisuals() {
        revealing = false;
        cosmetic = null;
        fading = false;
        wasVisible = false;
    }

    ProviderRow project(ProviderRow row, long now, FeedbackPolicy policy, Preset preset) {
        Reading r = row.reading;
        if (r.state != Reading.State.AVAILABLE || policy.owner != Display.BARS) {
            cancelVisuals();
            return row;
        }
        boolean hidden = policy.hideFull && r.range == Reading.Range.MAXIMUM && r.value >= r.high;
        boolean reduced = preset == Preset.REDUCED;
        float strength = policy.intensity * (reduced ? 0.35F : 1);
        if (wasVisible && hidden && enabled(Effect.FADE, policy, preset)) {
            fading = true;
            fadeStart = now;
        }
        wasVisible = !hidden;
        long duration = reduced ? FADE_MS / 2 : FADE_MS;
        if (!hidden || now - fadeStart >= duration || !enabled(Effect.FADE, policy, preset)) fading = false;
        float opacity = !hidden ? 1 : fading ? 1 - (now - fadeStart) / (float) duration : 0;

        // A provider may report while the pass is sampling, just after the shared frame timestamp.
        long age = Math.max(0, now - lastStart);
        if (age >= FLASH_MS || !enabled(Effect.FLASH, policy, preset)) revealing = false;
        if (revealing) {
            fading = false;
            return row.withEffect(1, strength * (1 - age / (float) FLASH_MS));
        }
        if (hidden || !enabled(cosmetic, policy, preset)) cosmetic = null;
        float highlight = 0;
        if (cosmetic != null) {
            long length = durationOf(cosmetic);
            float phase = Math.max(0, now - requested) / (float) length;
            if (phase >= 1) cosmetic = null;
            else if (cosmetic == Effect.FLASH) highlight = strength * (1 - phase);
            else if (cosmetic == Effect.PULSE) highlight = strength * (float) Math.sin(Math.PI * phase);
            else opacity *= 1 - 0.8F * strength * (float) Math.sin(Math.PI * phase);
        }
        return row.withEffect(opacity, highlight);
    }
}
