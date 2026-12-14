package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.integration.DefensiveRatings;
import com.mahghuuuls.justsomebars.client.integration.PotionCoreOverlay;
import com.mahghuuuls.justsomebars.core.DefenseOwnership;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.client.render.DefensiveRow;
import com.mahghuuuls.justsomebars.core.DefenseFrame;
import com.mahghuuuls.justsomebars.core.HudTrace;
import com.mahghuuuls.justsomebars.core.HudTrace.Reason;
import com.mahghuuuls.justsomebars.api.v1.Reading;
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
    private SurvivalLayout layout;
    private DefensiveRow row;

    DefenseOverlay(SurvivalLayout layout) {
        this.layout = layout;
        row = new DefensiveRow(layout.presentation);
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
    private int revision = -1;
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
        if (layout != ClientSetup.currentLayout()) {
            layout = ClientSetup.currentLayout();
            row = new DefensiveRow(layout.presentation);
            revision = -1;
        }
        if (revision != layout.revision()) {
            revision = layout.revision();
            Display armorOwner = layout.owner("justsomebars:armor", Display.HIDDEN);
            originalArmor = armorOwner == Display.ORIGINAL;
            showArmor = armorOwner == Display.BARS;
            showToughness = layout.owner("justsomebars:toughness", Display.HIDDEN) == Display.BARS;
            Display magic = layout.owner("justsomebars:magic_shielding", null);
            shield = magic == null ? DefenseOwnership.Shield.INHERIT : DefenseOwnership.Shield.valueOf(magic.name());
        }
        reserved = false;
        nativeStart = -1;
        PotionCoreOverlay.begin(DefenseOwnership.NATIVE);
        ratings = DefenseFrame.EMPTY;
        EntityPlayerSP player = mc.player;
        if (drawFailed || player == null || mc.getRenderViewEntity() != player || mc.gameSettings.hideGUI) return;
        if (ClientSetup.editor() != null) ClientSetup.editor().shieldAvailable(potionCore.verified);
        boolean armor = showArmor && !originalArmor;
        DefenseFrame raw = reader.read(player.getAttributeMap(), armor, showToughness, potionCore.verified);
        DefenseOwnership choice = DefenseOwnership.resolve(!originalArmor && (!armor || raw.armor != null),
                raw.toughness != null, shield, potionCore.present, potionCore.verified, raw.shielding != null);
        PotionCoreOverlay.begin(choice);
        ratings = choice.project(raw, layout);
        if (ratings.isEmpty()) row.clear();
        HudTrace trace = ClientSetup.trace();
        if (trace != null) {
            rating(trace, "armor", raw.armor, !choice.replaceArmor ? Display.ORIGINAL : armor ? Display.BARS : Display.HIDDEN,
                    potionCore.present && !potionCore.verified ? Reason.UNVERIFIED
                            : armor && !choice.replaceArmor ? Reason.ORIGINAL : null);
            rating(trace, "toughness", raw.toughness, showToughness ? Display.BARS : Display.HIDDEN,
                    potionCore.present && !potionCore.verified ? Reason.UNVERIFIED : null);
            rating(trace, "magic_shielding", raw.shielding, choice.drawShield ? Display.BARS
                            : choice.suppressShield ? Display.HIDDEN : Display.ORIGINAL,
                    !potionCore.present ? Reason.MOD_MISSING : !potionCore.verified ? Reason.UNVERIFIED
                            : choice.missingAnchor ? Reason.NO_ANCHOR : null);
        }
    }

    void inventory(HudTrace trace) {
        String id = "justsomebars:magic_shielding";
        if (!trace.rows.containsKey(id)) {
            trace.record(id, "potioncore", Reading.ABSENT, null, HudTrace.Rule.UNKNOWN,
                    !potionCore.present ? Reason.MOD_MISSING : !potionCore.verified ? Reason.UNVERIFIED : Reason.NO_FRAME);
        }
    }

    private void rating(HudTrace trace, String name, Double value, Display owner, Reason issue) {
        String id = "justsomebars:" + name;
        boolean always = layout.always(id);
        Reason state = owner == Display.ORIGINAL ? Reason.ORIGINAL : owner == Display.HIDDEN ? Reason.HIDDEN
                : value == null ? Reason.ABSENT : !always && value == 0 ? Reason.ZERO : Reason.UNKNOWN;
        trace.record(id, name.equals("magic_shielding") ? "potioncore" : "minecraft",
                value == null ? Reading.ABSENT : Reading.number(value), owner,
                always ? HudTrace.Rule.ALWAYS : HudTrace.Rule.HIDE_ZERO, issue == null ? state : issue);
    }

    private void reserve(RenderGameOverlayEvent event, boolean nativePass) {
        if (ratings.isEmpty() || reserved || layout.active() == null) return;
        int height = GuiIngameForge.left_height;
        // Only reuse Forge's empty native armor reservation when no decorations occupy it.
        if (nativePass && nativeStart >= 0 && height == nativeStart + 10
                && !PotionCoreOverlay.hasNativeDecoration()
                && ForgeHooks.getTotalArmorValue(Minecraft.getMinecraft().player) <= 0) {
            height = nativeStart;
        }
        try {
            row.measure(ratings, event.getResolution().getScaleFactor(), layout.active().frame);
            GuiIngameForge.left_height = height;
            reserved = true;
        } catch (RuntimeException failure) {
            restoreNative(failure);
        }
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
            row.draw(layout.active().frame, event.getResolution().getScaleFactor());
            HudTrace trace = ClientSetup.trace();
            if (trace != null) {
                if (ratings.armor != null) trace.drawn("justsomebars:armor");
                if (ratings.toughness != null) trace.drawn("justsomebars:toughness");
                if (ratings.shielding != null) trace.drawn("justsomebars:magic_shielding");
            }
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
