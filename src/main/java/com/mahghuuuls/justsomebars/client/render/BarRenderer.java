package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.api.v1.Style.Kind;
import com.mahghuuuls.justsomebars.core.BarColors;
import com.mahghuuuls.justsomebars.core.MeterEffects.Frame;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

final class BarRenderer {
    private BarRenderer() {}

    static void draw(int x, int top, MeterPlan plan, Entry entry, double fraction, int background,
                     float opacity, Frame effects, StyleTextures textures) {
        int width = plan.width, height = plan.height, pixels = plan.fill, segments = plan.segments;
        BarColors colors = textures.preferences().colors(entry.id);
        int track = colors.background == null ? background : colors.background;
        int alpha = Math.round(255 * opacity) << 24;
        // Back the inside edge even for one-pixel frames. Fill geometry remains two pixels inset.
        Gui.drawRect(x + 1, top + 1, x + width - 1, top + height - 1,
                (track & 0xffffff) | (Math.round((track >>> 24) * opacity) << 24));
        if (pixels > 0) {
            fill(x + 2, top + 2, width - 4, height - 4, pixels, fraction, entry, opacity, textures);
        }
        trail(x + 2, top + 2, width - 4, height - 4, pixels, effects, opacity);
        for (int i = 1; i < segments; i++) {
            int divider = x + 2 + Math.round((width - 4) * i / (float) segments);
            int tint = divider <= x + 2 + pixels ? 0x111422 : 0x566077;
            Gui.drawRect(divider, top + 2, divider + 1, top + height - 2, alpha | tint);
        }
        DynamicTexture border = textures.resolver.resolve(Kind.FRAME, entry.id, textures.preferences());
        if (border != null) {
            GlStateManager.enableBlend();
            int argb = colors.frame;
            GlStateManager.color((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F,
                    (argb & 255) / 255F, (argb >>> 24) / 255F * opacity);
            GlStateManager.bindTexture(border.getGlTextureId());
            drawFrame(x, top, width, height);
        }
        int marker = effects.markerPixel(width - 4);
        if (marker >= 0) {
            int at = x + 2 + marker;
            Gui.drawRect(at, top + 1, at + 1, top + height - 1, alpha | effects.markerRgb);
        }
    }

    // Repeat a tile in track coordinates. Only the tint sampling depends on the gradient mode.
    static void fill(int x, int y, int width, int height, int pixels, double fraction,
                     Entry entry, float opacity, StyleTextures textures) {
        DynamicTexture texture = textures.resolver.resolve(Kind.FILL, entry.id, textures.preferences());
        BarColors.Ramp ramp = textures.preferences().colors(entry.id).fill;
        boolean spatial = ramp != null && (ramp.mode == BarColors.Mode.FIXED || ramp.mode == BarColors.Mode.STRETCHED);
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 1);
        if (texture == null) GlStateManager.disableTexture2D();
        else GlStateManager.bindTexture(texture.getGlTextureId());
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        int step = spatial ? 1 : pixels;
        for (int i = 0; i < pixels; i += step) {
            int color = ramp == null ? 0xff000000 | entry.rgb : ramp.sample(i, width, pixels, fraction);
            int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
            int a = Math.round((color >>> 24) * opacity);
            double u = i / (double) Kind.FILL.width, end = (i + step) / (double) Kind.FILL.width;
            buffer.pos(x + i, y + height, 0).tex(u, 1).color(r, g, b, a).endVertex();
            buffer.pos(x + i + step, y + height, 0).tex(end, 1).color(r, g, b, a).endVertex();
            buffer.pos(x + i + step, y, 0).tex(end, 0).color(r, g, b, a).endVertex();
            buffer.pos(x + i, y, 0).tex(u, 0).color(r, g, b, a).endVertex();
        }
        tess.draw();
        GlStateManager.enableTexture2D();
    }

    static void trail(int x, int y, int width, int height, int fill, Frame effects, float opacity) {
        int end = (int) Math.round(width * effects.edge);
        if (end <= fill) return;
        int alpha = Math.round(255 * effects.opacity * opacity);
        Gui.drawRect(x + fill, y, x + end, y + height, (alpha << 24) | effects.color);
    }

    // Stretch only the center pixel on each edge. The four corners stay at native scale.
    private static void drawFrame(int x, int y, int width, int height) {
        for (int row = 0; row < 3; row++) {
            int v = row == 0 ? 0 : row + 3;
            int dy = row == 2 ? height - 4 : v;
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) continue;
                int u = col == 0 ? 0 : col + 3;
                int dx = col == 2 ? width - 4 : u;
                Gui.drawScaledCustomSizeModalRect(x + dx, y + dy, u, v,
                        col == 1 ? 1 : 4, row == 1 ? 1 : 4,
                        col == 1 ? width - 8 : 4, row == 1 ? height - 8 : 4, 9, 9);
            }
        }
    }
}
