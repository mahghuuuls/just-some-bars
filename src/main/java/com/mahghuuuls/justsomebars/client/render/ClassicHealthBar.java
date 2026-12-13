package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

public final class ClassicHealthBar {
    public static final int HEIGHT = 12;
    private static final int WIDTH = 80;
    private static final ResourceLocation FILL =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/fills/classic.png");
    private static final ResourceLocation FRAME =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/frames/classic.png");
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    private ClassicHealthBar() {}

    public static void draw(HealthFrame frame, int left, int top, int guiScale) {
        Minecraft mc = Minecraft.getMinecraft();
        TextureManager textures = mc.getTextureManager();
        int x = left + 11;
        HudDrawing.withState(() -> {
            textures.bindTexture(ICONS);
            Gui.drawModalRectWithCustomSizedTexture(left, top + 2, 16, 0, 9, 9, 256, 256);
            Gui.drawModalRectWithCustomSizedTexture(left, top + 2, 52, 0, 9, 9, 256, 256);

            drawMeter(x, top, WIDTH, frame.fillWidth(WIDTH - 4), 0xff3840, 0xff401e23, 0, 1);
            HudDrawing.drawValue(mc.fontRenderer, Integer.toString(MathHelper.ceil(frame.current)),
                    x, top, WIDTH, HEIGHT, guiScale);
        });
    }

    /** Mirror the vanilla icon to the outside edge of the right column. */
    public static void drawSurvival(int x, int top, boolean air, int value) {
        HudDrawing.withState(() -> {
            Minecraft.getMinecraft().getTextureManager().bindTexture(ICONS);
            if (air) {
                Gui.drawModalRectWithCustomSizedTexture(x + 82, top + 2, 16, 18, 9, 9, 256, 256);
            } else {
                Gui.drawModalRectWithCustomSizedTexture(x + 82, top + 2, 16, 27, 9, 9, 256, 256);
                Gui.drawModalRectWithCustomSizedTexture(x + 82, top + 2, 52, 27, 9, 9, 256, 256);
            }
            int pixels = Math.round((WIDTH - 4) * value / (air ? 300F : 20F));
            drawMeter(x, top, WIDTH, pixels, air ? 0x59d6f4 : 0xee9735,
                    air ? 0xff133249 : 0xff402616, 0, 1);
        });
    }

    static void drawMeter(int x, int top, int width, int pixels, int rgb, int background, int segments, float opacity) {
        background = (background & 0xffffff) | (Math.round(255 * opacity) << 24);
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        Gui.drawRect(x + 2, top + 2, x + width - 2, top + HEIGHT - 2, background);
        GlStateManager.enableBlend();
        if (pixels > 0) {
            textures.bindTexture(FILL);
            GlStateManager.color(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, opacity);
            Gui.drawScaledCustomSizeModalRect(x + 2, top + 2, 0, 0, 16, 8, pixels, 8, 16, 8);
        }
        for (int i = 1; i < segments; i++) {
            int divider = x + 2 + Math.round((width - 4) * i / (float) segments);
            Gui.drawRect(divider, top + 2, divider + 1, top + HEIGHT - 2, background);
        }
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, opacity);
        textures.bindTexture(FRAME);
        drawFrame(x, top, width);
    }

    // Stretch only the center pixel on each edge. The four corners stay at native scale.
    private static void drawFrame(int x, int y, int width) {
        for (int row = 0; row < 3; row++) {
            int v = row == 0 ? 0 : row + 3;
            int dy = row == 2 ? HEIGHT - 4 : v;
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) continue;
                int u = col == 0 ? 0 : col + 3;
                int dx = col == 2 ? width - 4 : u;
                Gui.drawScaledCustomSizeModalRect(x + dx, y + dy, u, v,
                        col == 1 ? 1 : 4, row == 1 ? 1 : 4,
                        col == 1 ? width - 8 : 4, row == 1 ? HEIGHT - 8 : 4, 9, 9);
            }
        }
    }
}
