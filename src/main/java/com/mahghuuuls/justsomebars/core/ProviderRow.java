package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;

public final class ProviderRow {
    public final Entry entry;
    public final Reading reading;

    public final MeterEffects.Frame effects;
    public final float opacity;
    public final float highlight;

    ProviderRow(Entry entry, Reading reading, MeterEffects.Frame effects) {
        this(entry, reading, effects, 1, 0);
    }

    public ProviderRow sample(Reading value, MeterEffects.Frame frame) {
        return new ProviderRow(entry, value, frame);
    }

    ProviderRow withEffect(float opacity, float highlight) {
        return opacity == 1 && highlight == 0 ? this : new ProviderRow(entry, reading, effects, opacity, highlight);
    }

    private ProviderRow(Entry entry, Reading reading, MeterEffects.Frame effects, float opacity, float highlight) {
        this.effects = effects;
        this.opacity = opacity;
        this.highlight = highlight;
        this.entry = entry;
        this.reading = reading;
    }
}
