package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.integration.DefensiveRatings;
import com.mahghuuuls.justsomebars.client.integration.PotionCoreOverlay;
import com.mahghuuuls.justsomebars.core.DefenseOwnership;
import com.mahghuuuls.justsomebars.client.render.DefensiveRow;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;

import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL;
import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ARMOR;

public final class DefenseOverlay {
    private final SurvivalLayout layout;
    private final DefensiveRow row = new DefensiveRow();

    DefenseOverlay(SurvivalLayout layout) {
        this.layout = layout;
        ((net.minecraft.client.resources.IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                .registerReloadListener(manager -> row.clear());
    }

    private boolean showArmor;
    private boolean showToughness;
    private boolean drawFailed;
    private final PotionCoreOverlay potionCore = PotionCoreOverlay.detect();
    private boolean originalArmor;
    private DefenseOwnership.Shield shield = DefenseOwnership.Shield.INHERIT;
    private final DefensiveRatings reader = new DefensiveRatings();
    private DefenseFrame ratings = DefenseFrame.EMPTY;
    private boolean reserved;
    private int top;
    private int nativeStart;

    void toggleArmor() {
        originalArmor = false;
        showArmor = !showArmor;
        drawFailed = false;
    }

    void toggleNative() {
        originalArmor = !originalArmor;
        drawFailed = false;
    }

    void cycleShield() {
        DefenseOwnership.Shield[] choices = DefenseOwnership.Shield.values();
        shield = choices[(shield.ordinal() + 1) % choices.length];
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
            if (PotionCoreOverlay.frame().replaceArmor) {
                event.setCanceled(true);
                reserve(event, false);
            } else {
                nativeStart = GuiIngameForge.left_height;
            }
        }
    }

    private void begin(Minecraft mc) {
        reserved = false;
        nativeStart = -1;
        PotionCoreOverlay.begin(DefenseOwnership.NATIVE);
        ratings = DefenseFrame.EMPTY;
        EntityPlayerSP player = mc.player;
        if (drawFailed || player == null || mc.getRenderViewEntity() != player || mc.gameSettings.hideGUI) return;
        boolean armor = showArmor && !originalArmor;
        DefenseFrame raw = reader.read(player.getAttributeMap(), armor, showToughness, potionCore.verified);
        DefenseOwnership choice = DefenseOwnership.resolve(!originalArmor && (!armor || raw.armor != null),
                raw.toughness != null, shield, potionCore.present, potionCore.verified, raw.shielding != null);
        PotionCoreOverlay.begin(choice);
        ratings = choice.project(raw, layout);
        if (ratings.isEmpty()) row.clear();
    }

    private void reserve(RenderGameOverlayEvent event, boolean nativePass) {
        if (ratings.isEmpty() || reserved) return;
        int height = GuiIngameForge.left_height;
        // Forge 1.12.2 reserves ten pixels even when level == 0. Leave other reservations intact.
        if (nativePass && nativeStart >= 0 && height == nativeStart + 10
                && !PotionCoreOverlay.hasNativeDecoration()
                && ForgeHooks.getTotalArmorValue(Minecraft.getMinecraft().player) <= 0) {
            height = nativeStart;
        } else {
            GuiIngameForge.left_height += DefensiveRow.HEIGHT + 1;
        }
        top = event.getResolution().getScaledHeight() - height;
        reserved = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(RenderGameOverlayEvent.Post event) {
        // Native decorations need the original left_height through ARMOR Post.
        if (event.getType() == ARMOR) reserve(event, true);
        if (event.getType() != ALL) return;
        PotionCoreOverlay.begin(DefenseOwnership.NATIVE);
        if (!reserved) return;
        reserved = false;
        try {
            row.draw(ratings, event.getResolution().getScaledWidth() / 2 - 91,
                    top, event.getResolution().getScaleFactor());
        } catch (RuntimeException failure) {
            restoreNative(failure);
        }
    }

    private void restoreNative(RuntimeException failure) {
        drawFailed = true;
        ratings = DefenseFrame.EMPTY;
        LogManager.getLogger("justsomebars").error("Restoring vanilla armor after ratings failure", failure);
    }
}
