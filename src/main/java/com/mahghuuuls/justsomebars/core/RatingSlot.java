package com.mahghuuuls.justsomebars.core;

/** A temporarily hidden Fixed cell keeps both its measured width and its row height. */
public final class RatingSlot {
    private int reserved;
    private int width;
    private int step;

    public void clear() {
        reserved = width = step = 0;
    }

    public void measure(boolean fixed, MeterPlan plan, Presentation.Spec spec, int minimum,
                        int guiScale, int fontHeight) {
        int icon = spec.icon ? spec.iconSize : 0;
        int spacing = (icon == 0 ? 0 : icon + 1) + 4;
        int visible = plan == null ? 0 : spacing + plan.labelWidth;
        reserved = fixed ? Math.max(reserved, Math.max(visible, minimum + spacing)) : 0;
        width = fixed ? reserved : visible;
        int text = MeterPlan.extent(fontHeight - 2, spec.textScale(guiScale), guiScale);
        // Keep the bar grid even when only small icons or a fixed reservation occupy this row.
        step = width == 0 ? 0 : Math.max(spec.height, Math.max(icon, text)) + spec.gap;
    }

    public int width() { return width; }
    public int step() { return step; }
}
