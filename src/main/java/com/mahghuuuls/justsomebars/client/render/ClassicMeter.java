package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

final class ClassicMeter {
    private static final ResourceLocation FILL =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/fills/classic.png");
    private static final ResourceLocation FRAME =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/frames/classic.png");
    private ClassicMeter() {}

    static void draw(int x, int top, int width, int height, int pixels, int rgb, int background, int segments, float opacity) {
        background = (background & 0xffffff) | (Math.round(255 * opacity) << 24);
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        Gui.drawRect(x + 2, top + 2, x + width - 2, top + height - 2, background);
        GlStateManager.enableBlend();
        if (pixels > 0) {
            textures.bindTexture(FILL);
            GlStateManager.color(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, opacity);
            Gui.drawScaledCustomSizeModalRect(x + 2, top + 2, 0, 0, 16, 8, pixels, height - 4, 16, 8);
        }
        for (int i = 1; i < segments; i++) {
            int divider = x + 2 + Math.round((width - 4) * i / (float) segments);
            // The empty track needs contrast too, so remaining charges can be counted.
            int tint = divider <= x + 2 + pixels ? 0x111422 : 0x566077;
            Gui.drawRect(divider, top + 2, divider + 1, top + height - 2, (background & 0xff000000) | tint);
        }
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, opacity);
        textures.bindTexture(FRAME);
        drawFrame(x, top, width, height);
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
