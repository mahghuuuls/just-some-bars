package com.mahghuuuls.justsomebars.client.render;

import com.mahghuuuls.justsomebars.Tags;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.RatingSlot;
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

    private final RatingSlot armor = new RatingSlot();
    private final RatingSlot toughness = new RatingSlot();

    public void clear() {
        armor.advance(false, 0, 0);
        toughness.advance(false, 0, 0);
    }

    public void draw(DefenseFrame ratings, int left, int top, int scale) {
        Minecraft mc = Minecraft.getMinecraft();
        HudDrawing.withState(() -> {
            int x = left;
            int fixed = mc.fontRenderer.getStringWidth("00") + 14;
            int armorWidth = 0;
            int toughnessWidth = 0;
            if (ratings.armor != null) {
                mc.getTextureManager().bindTexture(ICONS);
                Gui.drawModalRectWithCustomSizedTexture(x, top, 34, 9, 9, 9, 256, 256);
                armorWidth = drawLabel(mc, DefenseFrame.label(ratings.armor), x, top, scale);
            }
            x += armor.advance(ratings.fixedArmor, armorWidth, fixed);
            if (ratings.toughness != null) {
                GlStateManager.color(1, 1, 1, 1);
                mc.getTextureManager().bindTexture(TOUGHNESS);
                Gui.drawModalRectWithCustomSizedTexture(x, top, 0, 0, 9, 9, 9, 9);
                toughnessWidth = drawLabel(mc, DefenseFrame.label(ratings.toughness), x, top, scale);
            }
            x += toughness.advance(ratings.fixedToughness, toughnessWidth, fixed);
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
