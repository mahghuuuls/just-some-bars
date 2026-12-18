package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.client.editor.LayoutScreen;
import com.mahghuuuls.justsomebars.api.v1.Entry.Mode;
import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.HealthFrame.Bonus;
import com.mahghuuuls.justsomebars.core.HudTrace;
import com.mahghuuuls.justsomebars.core.HudTrace.Reason;
import com.mahghuuuls.justsomebars.core.MeterEffects;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import com.mahghuuuls.justsomebars.core.Presentation;
import com.mahghuuuls.justsomebars.core.HealthFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import com.mahghuuuls.justsomebars.core.HudGroups;
import com.mahghuuuls.justsomebars.api.v1.Entry.Side;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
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
    private MeterPlan plan, badge;
    private int revision = -1;
    private Presentation.Spec spec;
    private boolean claimed;
    private SurvivalLayout layout = ClientSetup.LAYOUT;
    private MeterEffects.Clock healthClock = layout.effects.new Clock(MeterDrawing.HEALTH.id);
    private MeterEffects.Clock bonusClock = layout.effects.new Clock(MeterDrawing.BONUS.id);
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
        } else if (event.getType() == HEALTH && layout.active() != null && frame.owner != HealthFrame.Owner.ORIGINAL) {
            if (!claimed && frame.owner == HealthFrame.Owner.BARS) {
                try {
                    measure(event);
                    claimed = true;
                } catch (RuntimeException failure) {
                    restoreNative(failure);
                    return;
                }
            }
            event.setCanceled(true);
        }
    }

    private void measure(RenderGameOverlayEvent.Pre event) {
        int scale = event.getResolution().getScaleFactor();
        int space = event.getResolution().getScaledWidth() / 2;
        plan = MeterDrawing.measure(MeterDrawing.HEALTH, health, spec, scale, space);
        badge = choice == Bonus.BESIDE || (choice == Bonus.OVERLAY && bonus.value > bonus.high)
                ? MeterDrawing.badge(plan, bonus, bonusSpec, space, scale) : null;
        MeterPlan separate = choice == Bonus.SEPARATE
                ? MeterDrawing.measure(MeterDrawing.BONUS, bonus, bonusSpec, scale, space) : null;
        LayoutScreen editor = ClientSetup.editor();
        if (editor != null) {
            editor.record(MeterDrawing.HEALTH, plan);
            if (badge != null) editor.record(MeterDrawing.BONUS, badge);
            if (separate != null) editor.record(MeterDrawing.BONUS, separate);
        }
        HudGroups.Frame rows = layout.active().frame;
        int badgeIcon = badge == null ? 0 : badge.iconSize - spec.height;
        int badgeText = badge == null ? 0 : badge.labelHeight - spec.height;
        rows.overflow(MeterDrawing.HEALTH.id, Math.max(plan.above(), Math.max(badgeIcon + 1, badgeText) / 2),
                Math.max(plan.below(), Math.max(badgeIcon, badgeText + 1) / 2), 0);
        rows.add(MeterDrawing.HEALTH.id, Side.LEFT, Integer.MIN_VALUE,
                plan.outerWidth + (badge == null ? 0 : badge.outerWidth + 3), spec.height, spec.gap);
        if (choice == Bonus.SEPARATE || (layout.bonus == Bonus.SEPARATE
                && layout.reserves(MeterDrawing.BONUS.id, false))) {
            if (separate != null) {
                int reserved = bonusSpec.width + (bonusSpec.icon ? bonusSpec.iconSize + 2 : 0);
                rows.overflow(MeterDrawing.BONUS.id, separate.above(), separate.below(), separate.outerWidth - reserved);
            }
            rows.add(MeterDrawing.BONUS.id, Side.LEFT, Integer.MIN_VALUE + 1,
                    bonusSpec.width + (bonusSpec.icon ? bonusSpec.iconSize + 2 : 0), bonusSpec.height, bonusSpec.gap);
        }
    }

    void begin(EntityPlayerSP player) {
        SurvivalLayout selected = ClientSetup.currentLayout();
        if (layout != selected || revision != selected.revision()) {
            layout = selected;
            revision = layout.revision();
            healthClock = layout.effects.new Clock(MeterDrawing.HEALTH.id);
            bonusClock = layout.effects.new Clock(MeterDrawing.BONUS.id);
            owner = HealthFrame.Owner.valueOf(layout.owner(MeterDrawing.HEALTH.id, Display.BARS).name());
        }
        claimed = false;
        frame = HealthFrame.ORIGINAL;
        try {
            if (player != null && owner != HealthFrame.Owner.ORIGINAL) {
                frame = HealthFrame.capture(owner, player.getHealth(), player.getMaxHealth(),
                        player.getAbsorptionAmount());
            }
            HealthFrame actual = frame;
            if (ClientSetup.editor() != null && frame.owner == HealthFrame.Owner.BARS) {
                frame = ClientSetup.editor().sample(frame);
            }
            spec = layout.presentation.get(MeterDrawing.HEALTH.id);
            bonusSpec = layout.presentation.get(MeterDrawing.BONUS.id);
            health = frame.reading();
            bonus = frame.bonus();
            boolean numeric = MeterPlan.resolve(MeterDrawing.HEALTH, health, spec) == Mode.VALUE;
            choice = frame.effective(layout.bonus, numeric);
            HudTrace trace = ClientSetup.trace();
            if (trace != null) {
                Display display = Display.valueOf(frame.owner.name());
                Reason state = display == Display.ORIGINAL ? Reason.ORIGINAL
                        : display == Display.HIDDEN ? Reason.HIDDEN : Reason.UNKNOWN;
                trace.record(MeterDrawing.HEALTH.id, "minecraft", health, display, HudTrace.Rule.AVAILABLE, state);
                trace.record(MeterDrawing.BONUS.id, "minecraft", bonus, display, HudTrace.Rule.ABSORPTION,
                        display != Display.BARS ? state : bonus.value == 0 ? Reason.ZERO
                                : choice == Bonus.HIDDEN ? Reason.HIDDEN : Reason.UNKNOWN);
            }
            long now = System.nanoTime() / 1_000_000L;
            Object identity = session.get();
            if (frame == actual) {
                healthEffect = healthClock.sample(identity, health, !numeric, true, now);
                bonusEffect = bonusClock.sample(identity, bonus,
                        choice == Bonus.SEPARATE || choice == Bonus.OVERLAY, true, now);
            } else {
                healthEffect = bonusEffect = MeterEffects.Frame.NONE;
            }
        } catch (RuntimeException failure) {
            restoreNative(failure);
        }
    }

    @SubscribeEvent
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.getType() == ALL && claimed) {
            claimed = false;
            try {
                if (layout.active() == null) return;
                HudGroups.Frame rows = layout.active().frame;
                HudGroups.Box box = rows.box(MeterDrawing.HEALTH.id);
                if (box == null) return;
                MeterDrawing.draw(MeterDrawing.HEALTH, health, spec, box, event.getResolution(), 1, 0, healthEffect);
                HudTrace trace = ClientSetup.trace();
                if (trace != null) trace.drawn(MeterDrawing.HEALTH.id);
                if (choice == Bonus.SEPARATE) {
                    MeterDrawing.draw(MeterDrawing.BONUS, bonus, bonusSpec, rows.box(MeterDrawing.BONUS.id),
                            event.getResolution(), 1, 0, bonusEffect);
                }
                int edge = box.edge(Side.LEFT);
                if (choice == Bonus.OVERLAY) MeterDrawing.strip(plan, bonus, bonusEffect, edge, box.bottom);
                if (badge != null) MeterDrawing.beside(plan, badge, edge, box.bottom, event.getResolution().getScaleFactor());
                if (trace != null && choice != Bonus.HIDDEN) trace.drawn(MeterDrawing.BONUS.id);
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
