package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.integration.DefensiveRatings;
import com.mahghuuuls.justsomebars.client.render.DefensiveRow;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;

import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL;
import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ARMOR;

public final class DefenseOverlay {
    private boolean showArmor;
    private boolean showToughness;
    private boolean drawFailed;
    private boolean ownsArmor;
    private final DefensiveRatings reader = new DefensiveRatings();
    private DefenseFrame ratings = DefenseFrame.EMPTY;
    private boolean reserved;
    private int top;

    void toggleArmor() {
        showArmor = !showArmor;
        drawFailed = false;
    }

    void toggleToughness() {
        showToughness = !showToughness;
        drawFailed = false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void before(RenderGameOverlayEvent.Pre event) {
        if (event.getType() == ALL) {
            begin(Minecraft.getMinecraft());
        } else if (event.getType() == ARMOR) {
            if (ownsArmor) event.setCanceled(true);
            if (!ratings.isEmpty() && !reserved) {
                top = event.getResolution().getScaledHeight() - GuiIngameForge.left_height;
                GuiIngameForge.left_height += DefensiveRow.HEIGHT + 1;
                reserved = true;
            }
        }
    }

    private void begin(Minecraft mc) {
        reserved = false;
        ownsArmor = false;
        ratings = DefenseFrame.EMPTY;
        EntityPlayerSP player = mc.player;
        if (drawFailed || player == null || mc.getRenderViewEntity() != player || mc.gameSettings.hideGUI) return;
        if (showArmor || showToughness) {
            ratings = reader.read(player.getAttributeMap(), showArmor, showToughness);
        }
        // Hidden suppresses vanilla too. An unavailable requested rating instead releases control.
        ownsArmor = !showArmor || ratings.armor != null;
        ratings = ratings.visible(false, false);
    }

    @SubscribeEvent
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.getType() != ALL || !reserved) return;
        reserved = false;
        try {
            DefensiveRow.draw(ratings, event.getResolution().getScaledWidth() / 2 - 91,
                    top, event.getResolution().getScaleFactor());
        } catch (RuntimeException failure) {
            restoreNative(failure);
        }
    }

    private void restoreNative(RuntimeException failure) {
        drawFailed = true;
        ownsArmor = false;
        ratings = DefenseFrame.EMPTY;
        LogManager.getLogger("justsomebars").error("Restoring vanilla armor after ratings failure", failure);
    }
}
