package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import com.mahghuuuls.justsomebars.core.XpLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumHandSide;

/** Only the verified Forge level pass uses this bridge. */
public final class XpDrawing {
    public interface Installed {}
    private static XpLevel.Placement active;
    private static int remaining, origin, top;
    private XpDrawing() {}

    public static XpLevel.Placement place(SurvivalLayout layout, HudGroups.Frame frame, int w, int h,
                                          int gui, FontRenderer font, String text) {
        Minecraft mc = Minecraft.getMinecraft();
        int opposite = mc.player != null && mc.player.getPrimaryHand() == EnumHandSide.LEFT ? 1 : -1;
        int hand = mc.player != null && !mc.player.getHeldItemOffhand().isEmpty() ? opposite : 0;
        int cooldown = mc.player != null && mc.gameSettings.attackIndicator == 2
                && mc.player.getCooledAttackStrength(0) < 1 ? -opposite : 0;
        return layout.xp.place(frame, w, h, font.getStringWidth(text), font.FONT_HEIGHT, gui,
                layout.presentation.get(null).textScale(gui), hand, cooldown);
    }

    /** Editor-only synthetic level. Never invoked from the native pass. */
    public static void sample(FontRenderer font, String text, XpLevel.Placement p, int dx, int dy) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(dx + p.x, dy + p.y, 0);
            GlStateManager.scale(p.scale, p.scale, 1);
            font.drawString(text, 1, 0, 0);
            font.drawString(text, -1, 0, 0);
            font.drawString(text, 0, 1, 0);
            font.drawString(text, 0, -1, 0);
            font.drawString(text, 0, 0, 8453920);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    static void clear() { remaining = 0; active = null; }

    public static int stroke(FontRenderer font, String text, int x, int y, int color, int w, int h) {
        boolean success = false;
        try {
            if (remaining == 0) {
                // The verified first call is the right outline. No per-stroke measurements.
                origin = x - 1;
                top = y;
                remaining = 5;
                active = ClientSetup.providers == null ? null : ClientSetup.providers.level(font, text, w, h);
            }
            int result = draw(font, text, x, y, color);
            success = true;
            return result;
        } finally {
            if (!success || --remaining == 0) clear();
        }
    }

    private static int draw(FontRenderer font, String text, int x, int y, int color) {
        XpLevel.Placement p = active;
        if (p == null || p.side == XpLevel.Position.VANILLA) return font.drawString(text, x, y, color);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(p.x, p.y, 0);
            GlStateManager.scale(p.scale, p.scale, 1);
            return font.drawString(text, x - origin, y - top, color);
        } finally {
            GlStateManager.popMatrix();
        }
    }
}
