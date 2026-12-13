package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;
import com.mahghuuuls.justsomebars.core.ProviderRow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.ResourceLocation;

import java.math.BigDecimal;
import java.util.Map;
import java.util.WeakHashMap;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import net.minecraft.client.gui.FontRenderer;

public final class ProviderDrawing {
    // Keys are immutable registration definitions. Cached values never retain the key or a player.
    private static final Map<Entry, Presentation> CACHE = new WeakHashMap<>();

    public static void invalidate() {
        CACHE.clear();
    }

    private static final class Presentation {
        final ResourceLocation icon;
        double value = Double.NaN;
        String text;
        int width;
        boolean unicode;
        FontRenderer font;

        Presentation(Entry entry) {
            icon = entry.icon == null ? null : new ResourceLocation(entry.icon);
        }

        void measure(FontRenderer renderer, double current) {
            if (value == current && font == renderer && unicode == renderer.getUnicodeFlag()) return;
            text = BigDecimal.valueOf(current).stripTrailingZeros().toPlainString();
            width = renderer.getStringWidth(text);
            font = renderer;
            unicode = renderer.getUnicodeFlag();
            value = current;
        }
    }

    private ProviderDrawing() {}

    public static void draw(ProviderRow row, int left, int top, int scale) {
        Minecraft mc = Minecraft.getMinecraft();
        Presentation view = CACHE.computeIfAbsent(row.entry, Presentation::new);
        HudDrawing.withState(() -> {
            if (row.entry.icon != null) {
                net.minecraft.client.renderer.GlStateManager.color(1, 1, 1, row.opacity);
                mc.getTextureManager().bindTexture(view.icon);
                Gui.drawModalRectWithCustomSizedTexture(left, top + 2, 0, 0, 9, 9, 9, 9);
            }
            int x = left + (row.entry.icon == null ? 0 : 11);
            int available = left + 91 - x;
            if (row.mode != Mode.BAR && row.mode != Mode.SEGMENTED) {
                view.measure(mc.fontRenderer, row.reading.value);
            }
            int width = available;
            if (row.mode == Mode.BESIDE) width = Math.max(12, available - view.width - 4);
            if (row.mode != Mode.VALUE) {
                int segments = row.mode == Mode.SEGMENTED ? row.entry.segments : 0;
                int pixels = (int) Math.round((width - 4) * row.fraction());
                ClassicHealthBar.drawMeter(x, top, width, pixels, row.entry.rgb, 0xff192135, segments, row.opacity);
            }
            if (row.highlight > 0) {
                int alpha = Math.round(row.highlight * 170);
                Gui.drawRect(x, top, x + available, top + 12, (alpha << 24) | 0xff3535);
            }
            if (row.mode == Mode.BESIDE) {
                HudDrawing.drawValue(mc.fontRenderer, view.text, x + width, top, available - width, 12, scale, view.width, row.opacity);
            } else if (row.mode == Mode.VALUE || row.mode == Mode.INSIDE) {
                HudDrawing.drawValue(mc.fontRenderer, view.text, x, top, width, 12, scale, view.width, row.opacity);
            }
        });
    }
}
