package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Feedback.Effect;
import com.mahghuuuls.justsomebars.api.v1.Reading;

/** Editor-only timeline. Never receives a registration or a player session token. */
public final class FeedbackSample {
    private final FeedbackTimeline timeline = new FeedbackTimeline();
    private final MeterEffects.Clock trail;
    private final SurvivalLayout layout;
    private final Entry entry;
    private final FeedbackPolicy policy;
    private final Reading value;
    private final boolean recommended;

    public FeedbackSample(SurvivalLayout layout, Entry entry, Reading source, Effect effect, long now) {
        this.layout = layout;
        this.entry = entry;
        this.policy = layout.policy(entry);
        recommended = source.recommendTrail || entry.id.equals("justsomebars:health")
                || entry.id.equals("justsomebars:absorption");
        trail = layout.effects.new Clock(entry.id);
        value = Reading.resource(50, 100);
        if (effect == null) {
            trail.sample(this, Reading.resource(100, 100), true, recommended, now);
            trail.sample(this, value, true, recommended, now);
        } else if (effect == Effect.FLASH) timeline.confirm(1, now, policy, layout.effects.preset());
        else timeline.request(effect, now, policy, layout.effects.preset());
    }

    public ProviderRow frame(long now) {
        MeterEffects.Frame effects = trail.sample(this, value, true, recommended, now);
        return timeline.project(new ProviderRow(entry, value, effects), now, policy, layout.effects.preset());
    }
}
