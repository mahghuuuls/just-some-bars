package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.Presentation.Content;
import com.mahghuuuls.justsomebars.core.Presentation.Format;
import com.mahghuuuls.justsomebars.core.Presentation.Spec;

import java.util.function.ToIntFunction;

/** Local bounds measured outward from the inner edge. No text decision changes the meter. */
public final class MeterPlan {
    public final Mode mode;
    public final Content content;
    public final String text;
    public final int rawWidth, labelWidth, labelHeight, width, height, iconSize;
    public final int fill, segments, outerWidth, labelOffset;
    public final float scale;
    public final boolean textOverflow, iconOverlap, segmentOverflow, outside;

    public MeterPlan(Entry entry, Reading reading, Spec spec, int guiScale, int space,
                     int fontHeight, ToIntFunction<String> measure) {
        if (reading.state != Reading.State.AVAILABLE) throw new IllegalArgumentException("Missing reading");
        Mode selected = entry.modes.contains(spec.mode) ? spec.mode : entry.preferred;
        mode = reading.range == Reading.Range.NONE ? Mode.VALUE : selected;
        content = LabelFormat.eligible(spec.content, reading) ? spec.content : Content.CURRENT;
        width = spec.width;
        height = spec.height;
        iconSize = spec.icon && entry.icon != null ? spec.iconSize : 0;
        int iconArea = iconSize == 0 ? 0 : iconSize + 2;
        scale = spec.textScale(guiScale);
        int inner = width - 4;
        fill = mode == Mode.VALUE ? 0 : (int) Math.round(inner * LabelFormat.fraction(reading));
        int count = mode == Mode.SEGMENTED ? entry.segments : 0;
        segments = Math.min(count, inner / 2);
        segmentOverflow = segments != count;
        iconOverlap = iconSize > height;
        boolean beside = mode == Mode.BESIDE;
        int budget = beside ? space - width - iconArea - 2 : mode == Mode.INSIDE ? inner : width;
        String candidate = "";
        int measured = 0;
        if (mode != Mode.BAR && mode != Mode.SEGMENTED) {
            candidate = LabelFormat.label(reading, content, spec.format == Format.COMPACT);
            measured = measure.applyAsInt(candidate);
            if (spec.format == Format.AUTOMATIC && extent(measured - 1, scale, guiScale) > budget) {
                String shorter = LabelFormat.label(reading, content, true);
                int shortWidth = measure.applyAsInt(shorter);
                if (shortWidth < measured) {
                    candidate = shorter;
                    measured = shortWidth;
                }
            }
        }
        text = candidate;
        rawWidth = measured;
        labelWidth = text.isEmpty() ? 0 : extent(measured - 1, scale, guiScale);
        labelHeight = text.isEmpty() ? 0 : extent(fontHeight - 2, scale, guiScale);
        textOverflow = !text.isEmpty() && (labelWidth > budget || labelHeight > height);
        // Keep long Exact text on its own side. Move only the outside icon, never the fill.
        if (beside) labelOffset = width + 2;
        else if (mode == Mode.VALUE) labelOffset = Math.max(0, width - labelWidth);
        else labelOffset = Math.max(0, (width - labelWidth) / 2);
        outerWidth = Math.max(width, labelOffset + labelWidth) + iconArea;
        outside = outerWidth > space;
    }

    public static int outline(float scale, int guiScale) {
        return Math.max(1, Math.round(scale * guiScale * 0.75F));
    }

    public static int extent(int ink, float scale, int guiScale) {
        return (int) Math.ceil((Math.ceil(ink * scale * guiScale) + 2 * outline(scale, guiScale)) / guiScale);
    }

    public int labelX(int center, boolean left) {
        return left ? center - labelOffset - labelWidth : center + labelOffset;
    }

    public boolean warning() {
        return textOverflow || iconOverlap || segmentOverflow || outside;
    }
}
