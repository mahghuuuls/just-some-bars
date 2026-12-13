package com.mahghuuuls.justsomebars.client.render;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.nio.FloatBuffer;

final class HudDrawing {
    private static final float LABEL_SCALE = 0.75F;
    // All rendering runs on the client thread. Keep native buffer allocation off the frame path.
    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(16);

    private HudDrawing() {}

    static void withState(Runnable draw) {
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean textured = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, COLOR);
        float red = COLOR.get(0), green = COLOR.get(1), blue = COLOR.get(2), opacity = COLOR.get(3);
        try {
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GlStateManager.color(1, 1, 1, 1);
            draw.run();
        } finally {
            GlStateManager.bindTexture(previousTexture);
            GlStateManager.tryBlendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            if (blend) GlStateManager.enableBlend();
            else GlStateManager.disableBlend();
            if (textured) GlStateManager.enableTexture2D();
            else GlStateManager.disableTexture2D();
            if (alpha) GlStateManager.enableAlpha();
            else GlStateManager.disableAlpha();
            GlStateManager.color(red, green, blue, opacity);
        }
    }

    static void drawValue(FontRenderer font, String text, int x, int top, int boxWidth, int boxHeight, int guiScale) {
        drawValue(font, text, x, top, boxWidth, boxHeight, guiScale, font.getStringWidth(text), 1);
    }

    static void drawValue(FontRenderer font, String text, int x, int top, int boxWidth, int boxHeight,
                          int guiScale, int measuredWidth, float opacity) {
        // FontRenderer treats near-zero alpha as an unspecified (opaque) color.
        int alpha = Math.round(opacity * 255);
        if (alpha < 4) return;
        int outline = (alpha << 24) | 0x36151c;
        int label = (alpha << 24) | 0xffffff;
        GlStateManager.enableBlend();
        // At 1x a smaller font would drop entire strokes from the bitmap.
        float scale = guiScale == 1 ? 1.0F : LABEL_SCALE;
        float pixels = scale * guiScale;
        int width = measuredWidth - 1;
        int height = font.FONT_HEIGHT - 2;
        float left = x + Math.round((boxWidth * guiScale - width * pixels) / 2) / (float) guiScale;
        float y = top + Math.round((boxHeight * guiScale - height * pixels) / 2) / (float) guiScale;
        float edge = Math.max(1, Math.round(pixels * 0.75F)) / pixels;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(left, y, 0);
            GlStateManager.scale(scale, scale, 1);
            font.drawString(text, -edge, 0, outline, false);
            font.drawString(text, edge, 0, outline, false);
            font.drawString(text, 0, -edge, outline, false);
            font.drawString(text, 0, edge, outline, false);
            font.drawString(text, 0, 0, label);
        } finally {
            GlStateManager.popMatrix();
        }
    }

}
