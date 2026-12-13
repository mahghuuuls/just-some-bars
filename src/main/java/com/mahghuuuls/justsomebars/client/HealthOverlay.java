package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;

import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL;
import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.HEALTH;

public final class HealthOverlay {
    private HealthFrame.Owner owner = HealthFrame.Owner.BARS;
    private HealthFrame frame = HealthFrame.ORIGINAL;
    private int bottom;
    private Presentation.Spec spec;
    private boolean claimed;

    void select(HealthFrame.Owner choice) {
        owner = choice;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void before(RenderGameOverlayEvent.Pre event) {
        if (event.getType() == ALL) {
            Minecraft mc = Minecraft.getMinecraft();
            begin(mc.gameSettings.hideGUI || mc.getRenderViewEntity() != mc.player ? null : mc.player);
        } else if (event.getType() == HEALTH && frame.owner != HealthFrame.Owner.ORIGINAL) {
            event.setCanceled(true);
            if (frame.owner == HealthFrame.Owner.BARS && !claimed) {
                spec = ClientSetup.LAYOUT.presentation.get(MeterDrawing.HEALTH.id);
                bottom = event.getResolution().getScaledHeight() - GuiIngameForge.left_height + 9;
                GuiIngameForge.left_height += spec.step();
                claimed = true;
            }
        }
    }

    void begin(EntityPlayerSP player) {
        claimed = false;
        frame = HealthFrame.ORIGINAL;
        if (player == null || owner == HealthFrame.Owner.ORIGINAL) return;
        try {
            frame = HealthFrame.capture(owner, player.getHealth(), player.getMaxHealth(),
                    player.getAbsorptionAmount());
        } catch (RuntimeException failure) {
            restoreNative(failure);
        }
    }

    @SubscribeEvent
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.getType() == ALL && claimed) {
            claimed = false;
            try {
                MeterDrawing.draw(MeterDrawing.HEALTH, frame.reading(), spec,
                        event.getResolution().getScaledWidth() / 2, bottom, event.getResolution().getScaleFactor(), 1, 0);
            } catch (RuntimeException failure) {
                restoreNative(failure);
            }
        }
    }

    private void restoreNative(RuntimeException failure) {
        // A canceled HEALTH event cannot be replayed. Leave subsequent passes alone.
        owner = HealthFrame.Owner.ORIGINAL;
        frame = HealthFrame.ORIGINAL;
        LogManager.getLogger("justsomebars").error("Restoring vanilla health after HUD failure", failure);
    }
}
