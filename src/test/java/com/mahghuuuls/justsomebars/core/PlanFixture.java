package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Reading;

import java.util.EnumSet;

/** A 100-pixel fill area with the real presentation resolver and a six-pixel test font. */
public final class PlanFixture {
    private PlanFixture() {}

    public static MeterPlan measure(Reading reading) {
        return measure(new Entry("test:entry", "Sample", null, EnumSet.allOf(Entry.Mode.class),
                Entry.Mode.INSIDE, Entry.Side.LEFT, 0, 0, 5), reading);
    }

    static MeterPlan measure(ProviderRow row) {
        return measure(row.entry, row.reading);
    }

    private static MeterPlan measure(Entry entry, Reading reading) {
        Presentation settings = new Presentation();
        settings.global(Presentation.Dimension.WIDTH, 104);
        return new MeterPlan(entry, reading, settings.get(entry.id), 1, 213, 9, text -> 6 * text.length());
    }
}
