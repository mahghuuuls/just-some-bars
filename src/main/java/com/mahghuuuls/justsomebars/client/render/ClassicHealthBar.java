package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.nio.FloatBuffer;

public final class ClassicHealthBar {
    public static final int HEIGHT = 12;
    private static final int WIDTH = 80;
    private static final float LABEL_SCALE = 0.75F;
    // All rendering runs on the client thread. Keep native buffer allocation off the frame path.
    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(16);
    private static final ResourceLocation FILL =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/fills/classic.png");
    private static final ResourceLocation FRAME =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/frames/classic.png");
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    private ClassicHealthBar() {}

    public static void draw(HealthFrame frame, int left, int top, int guiScale) {
        Minecraft mc = Minecraft.getMinecraft();
        TextureManager textures = mc.getTextureManager();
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
        int x = left + 11;
        try {
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GlStateManager.color(1, 1, 1, 1);
            textures.bindTexture(ICONS);
            Gui.drawModalRectWithCustomSizedTexture(left, top + 2, 16, 0, 9, 9, 256, 256);
            Gui.drawModalRectWithCustomSizedTexture(left, top + 2, 52, 0, 9, 9, 256, 256);

            Gui.drawRect(x + 2, top + 2, x + WIDTH - 2, top + HEIGHT - 2, 0xff401e23);
            GlStateManager.enableBlend();
            int pixels = frame.fillWidth(WIDTH - 4);
            if (pixels > 0) {
                textures.bindTexture(FILL);
                GlStateManager.color(1, 0.22F, 0.25F, 1);
                Gui.drawScaledCustomSizeModalRect(x + 2, top + 2, 0, 0, 16, 8, pixels, 8, 16, 8);
            }
            GlStateManager.color(1, 1, 1, 1);
            textures.bindTexture(FRAME);
            drawFrame(x, top);
            drawValue(mc.fontRenderer, Integer.toString(MathHelper.ceil(frame.current)), x, top, guiScale);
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

    private static void drawValue(FontRenderer font, String text, int x, int top, int guiScale) {
        // At 1x a smaller font would drop entire strokes from the bitmap.
        float scale = guiScale == 1 ? 1.0F : LABEL_SCALE;
        float pixels = scale * guiScale;
        int width = font.getStringWidth(text) - 1;
        int height = font.FONT_HEIGHT - 2;
        float left = x + Math.round((WIDTH * guiScale - width * pixels) / 2) / (float) guiScale;
        float y = top + Math.round((HEIGHT * guiScale - height * pixels) / 2) / (float) guiScale;
        float edge = Math.max(1, Math.round(pixels * 0.75F)) / pixels;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(left, y, 0);
            GlStateManager.scale(scale, scale, 1);
            font.drawString(text, -edge, 0, 0xff36151c, false);
            font.drawString(text, edge, 0, 0xff36151c, false);
            font.drawString(text, 0, -edge, 0xff36151c, false);
            font.drawString(text, 0, edge, 0xff36151c, false);
            font.drawString(text, 0, 0, 0xffffffff);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    // Stretch only the center pixel on each edge. The four corners stay at native scale.
    private static void drawFrame(int x, int y) {
        for (int row = 0; row < 3; row++) {
            int v = row == 0 ? 0 : row + 3;
            int dy = row == 2 ? HEIGHT - 4 : v;
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) continue;
                int u = col == 0 ? 0 : col + 3;
                int dx = col == 2 ? WIDTH - 4 : u;
                Gui.drawScaledCustomSizeModalRect(x + dx, y + dy, u, v,
                        col == 1 ? 1 : 4, row == 1 ? 1 : 4,
                        col == 1 ? WIDTH - 8 : 4, row == 1 ? HEIGHT - 8 : 4, 9, 9);
            }
        }
    }
}
