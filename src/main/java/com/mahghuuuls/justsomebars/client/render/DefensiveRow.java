package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

public final class DefensiveRow {
    public static final int HEIGHT = 9;
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
    private static final ResourceLocation TOUGHNESS =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/icons/toughness.png");
    private static final ResourceLocation SHIELD =
            new ResourceLocation(Tags.MOD_ID, "textures/gui/hud/icons/magic_shielding.png");

    private DefensiveRow() {}

    public static void draw(DefenseFrame ratings, int left, int top, int scale) {
        Minecraft mc = Minecraft.getMinecraft();
        HudDrawing.withState(() -> {
            int x = left;
            if (ratings.armor != null) {
                mc.getTextureManager().bindTexture(ICONS);
                Gui.drawModalRectWithCustomSizedTexture(x, top, 34, 9, 9, 9, 256, 256);
                x += drawLabel(mc, DefenseFrame.label(ratings.armor), x, top, scale);
            }
            if (ratings.toughness != null) {
                GlStateManager.color(1, 1, 1, 1);
                mc.getTextureManager().bindTexture(TOUGHNESS);
                Gui.drawModalRectWithCustomSizedTexture(x, top, 0, 0, 9, 9, 9, 9);
                x += drawLabel(mc, DefenseFrame.label(ratings.toughness), x, top, scale);
            }
            if (ratings.shielding != null) {
                GlStateManager.color(1, 1, 1, 1);
                mc.getTextureManager().bindTexture(SHIELD);
                Gui.drawModalRectWithCustomSizedTexture(x, top, 0, 0, 9, 9, 9, 9);
                drawLabel(mc, DefenseFrame.label(ratings.shielding), x, top, scale);
            }
        });
    }

    private static int drawLabel(Minecraft mc, String text, int x, int top, int scale) {
        int width = mc.fontRenderer.getStringWidth(text);
        HudDrawing.drawValue(mc.fontRenderer, text, x + 10, top, width, HEIGHT, scale);
        return 10 + width + 4;
    }
}
