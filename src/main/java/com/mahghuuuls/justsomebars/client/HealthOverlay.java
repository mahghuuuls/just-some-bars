package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.HealthFrame.Bonus;
import com.mahghuuuls.justsomebars.core.MeterEffects;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;

import java.util.function.Supplier;

import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL;
import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.HEALTH;

public final class HealthOverlay {
    private HealthFrame.Owner owner = HealthFrame.Owner.BARS;
    private HealthFrame frame = HealthFrame.ORIGINAL;
    private int bottom;
    private Presentation.Spec spec;
    private boolean claimed;
    private final SurvivalLayout layout = ClientSetup.LAYOUT;
    private final MeterEffects.Clock healthClock = layout.effects.new Clock(MeterDrawing.HEALTH.id);
    private final MeterEffects.Clock bonusClock = layout.effects.new Clock(MeterDrawing.BONUS.id);
    private MeterEffects.Frame healthEffect, bonusEffect;
    private Reading health, bonus;
    private Bonus choice;
    private Presentation.Spec bonusSpec;

    private final Supplier<Object> session;

    HealthOverlay(Supplier<Object> session) {
        this.session = session;
    }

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
                bottom = event.getResolution().getScaledHeight() - GuiIngameForge.left_height + 9;
                GuiIngameForge.left_height += spec.step();
                if (choice == Bonus.SEPARATE || (layout.bonus == Bonus.SEPARATE
                        && layout.reserves(MeterDrawing.BONUS.id, false))) {
                    GuiIngameForge.left_height += bonusSpec.step();
                }
                claimed = true;
            }
        }
    }

    void begin(EntityPlayerSP player) {
        claimed = false;
        frame = HealthFrame.ORIGINAL;
        try {
            if (player != null && owner != HealthFrame.Owner.ORIGINAL) {
                frame = HealthFrame.capture(owner, player.getHealth(), player.getMaxHealth(),
                        player.getAbsorptionAmount());
            }
            spec = layout.presentation.get(MeterDrawing.HEALTH.id);
            bonusSpec = layout.presentation.get(MeterDrawing.BONUS.id);
            health = frame.reading();
            bonus = frame.bonus();
            boolean numeric = MeterPlan.resolve(MeterDrawing.HEALTH, health, spec) == Mode.VALUE;
            choice = frame.effective(layout.bonus, numeric);
            long now = System.nanoTime() / 1_000_000L;
            Object identity = session.get();
            healthEffect = healthClock.sample(identity, health, !numeric, true, now);
            bonusEffect = bonusClock.sample(identity, bonus, choice == Bonus.SEPARATE || choice == Bonus.OVERLAY,
                    true, now);
        } catch (RuntimeException failure) {
            restoreNative(failure);
        }
    }

    @SubscribeEvent
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.getType() == ALL && claimed) {
            claimed = false;
            try {
                int center = event.getResolution().getScaledWidth() / 2;
                int scale = event.getResolution().getScaleFactor();
                MeterDrawing.draw(MeterDrawing.HEALTH, health, spec, center, bottom, scale, 1, 0, healthEffect);
                if (choice == Bonus.SEPARATE) {
                    MeterDrawing.draw(MeterDrawing.BONUS, bonus, bonusSpec, center, bottom - spec.step(),
                            scale, 1, 0, bonusEffect);
                } else if (choice != Bonus.HIDDEN) {
                    MeterPlan plan = MeterDrawing.measure(MeterDrawing.HEALTH, health, spec, scale, center);
                    if (choice == Bonus.OVERLAY) MeterDrawing.strip(plan, bonus, bonusEffect, center, bottom);
                    if (choice == Bonus.BESIDE || bonus.value > bonus.high) {
                        MeterDrawing.beside(plan, bonus, bonusSpec, center, bottom, scale);
                    }
                }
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
