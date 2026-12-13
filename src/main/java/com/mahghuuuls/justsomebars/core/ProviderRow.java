package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;

public final class ProviderRow {
    public final Entry entry;
    public final Reading reading;
    public final Entry.Mode mode;

    public final float opacity;
    public final float highlight;

    ProviderRow(Entry entry, Reading reading) {
        this(entry, reading, 1, 0);
    }

    ProviderRow withEffect(float opacity, float highlight) {
        return opacity == 1 && highlight == 0 ? this : new ProviderRow(entry, reading, opacity, highlight);
    }

    private ProviderRow(Entry entry, Reading reading, float opacity, float highlight) {
        this.opacity = opacity;
        this.highlight = highlight;
        this.entry = entry;
        this.reading = reading;
        mode = reading.range == Reading.Range.NONE ? Entry.Mode.VALUE : entry.preferred;
    }

    public double fraction() {
        if (reading.range == Reading.Range.NONE) return 0;
        double ratio = (reading.value - reading.low) / (reading.high - reading.low);
        return Math.max(0, Math.min(1, ratio));
    }
}
