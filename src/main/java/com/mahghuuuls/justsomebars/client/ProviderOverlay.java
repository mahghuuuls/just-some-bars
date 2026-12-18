package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.client.editor.LayoutScreen;
import com.mahghuuuls.justsomebars.core.MeterPlan;
import com.mahghuuuls.justsomebars.core.MeterEffects;
import com.mahghuuuls.justsomebars.core.ProviderRow;
import com.mahghuuuls.justsomebars.api.v1.Registration.Display;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import com.mahghuuuls.justsomebars.core.HudGroups.Box;
import com.mahghuuuls.justsomebars.core.SurvivalMeter;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import com.mahghuuuls.justsomebars.core.MountMeter;
import com.mahghuuuls.justsomebars.client.render.MeterDrawing;
import com.mahghuuuls.justsomebars.core.ProviderRegistry;
import com.mahghuuuls.justsomebars.core.HudTrace;
import com.mahghuuuls.justsomebars.core.HudTrace.Reason;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.FontRenderer;
import com.mahghuuuls.justsomebars.core.XpLevel;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL;
import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.FOOD;
import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.AIR;

public final class ProviderOverlay {
    final com.mahghuuuls.justsomebars.client.integration.StatusBoard statuses =
            com.mahghuuuls.justsomebars.client.integration.StatusBoard.detect();
    private final com.mahghuuuls.justsomebars.client.render.StatusDrawing statusDrawing =
            new com.mahghuuuls.justsomebars.client.render.StatusDrawing();
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ProviderRegistry registry;
    private Object token;
    private final java.util.Set<String> checked = new java.util.HashSet<>();

    void inventory(HudTrace trace) { registry.inventory(trace); }

    java.util.Set<String> registered() {
        java.util.Set<String> ids = new java.util.LinkedHashSet<>(registry.registered());
        ids.add(SurvivalLayout.MOUNT);
        return ids;
    }
    private EntityPlayerSP sessionPlayer;
    private WorldClient world;
    private NetHandlerPlayClient connection;
    private EntityPlayerSP player;

    private SurvivalLayout layout;
    private LayoutScreen editor;
    private final String jafs;
    private SurvivalLayout.Stack stack;
    private boolean underwater;
    private SurvivalLayout clockLayout;
    private int clockRevision;
    private MeterEffects.Clock hungerTrail, airTrail, mountTrail;
    private final MountMeter mount = new MountMeter(failure -> LogManager.getLogger("justsomebars")
            .error("Restoring native mount health after HUD failure", failure));
    private Entity ride;
    private Object rideScope;

    private void trackRide(Entity currentRide) {
        if (ride != currentRide) {
            ride = currentRide;
            rideScope = ride == null ? null : new Object();
        }
    }
    private ScaledResolution screen;
    private final SurvivalMeter food = meter("hunger");
    private final SurvivalMeter air = meter("air");

    private static SurvivalMeter meter(String name) {
        return new SurvivalMeter(failure -> LogManager.getLogger("justsomebars")
                .error("Restoring native " + name + " after HUD failure", failure));
    }

    ProviderOverlay(SurvivalLayout layout) {
        this.layout = layout;
        registry = new ProviderRegistry(this::current, this::attribute,
                (message, cause) -> LogManager.getLogger("justsomebars").warn(message, cause),
                this::session, () -> System.nanoTime() / 1_000_000L, layout);
        warnProvider("jawms", "1.5.0", "1.6.0");
        warnProvider("jass", "1.3.0", "1.4.0");
        ModContainer mod = Loader.instance().getIndexedModList().get("jafs");
        jafs = mod == null ? null : mod.getVersion();
        if (jafs != null && !"1.2.0".equals(jafs) && !"1.2.1".equals(jafs)) {
            LogManager.getLogger("justsomebars").warn("Untested JAFS version {}. Checking food row spacing.", jafs);
        }
        registry.start();
        ((IReloadableResourceManager) mc.getResourceManager())
                .registerReloadListener(manager -> MeterDrawing.reload(layout.styles, manager));
    }

    // Client initialization runs once. Version checks must never decide registration or ownership.
    private static void warnProvider(String id, String baseline, String candidate) {
        ModContainer mod = Loader.instance().getIndexedModList().get(id);
        if (mod == null) return;
        String version = mod.getVersion();
        if (!baseline.equals(version) && !candidate.equals(version)) {
            LogManager.getLogger("justsomebars").warn("Untested {} version {}. Keeping optional HUD registration available.", id, version);
        }
    }

    // A GUI toggle never resets replay protection. A new player, world or connection always does.
    Object session() {
        if (sessionPlayer != mc.player || world != mc.world || connection != mc.getConnection()) {
            trackRide(null);
            sessionPlayer = mc.player;
            world = mc.world;
            connection = mc.getConnection();
            token = sessionPlayer == null || world == null || connection == null ? null : new Object();
        }
        return token;
    }

    private boolean current() {
        return player != null && mc.player == player && mc.world != null && player.world == mc.world
                && mc.getRenderViewEntity() == player && !mc.gameSettings.hideGUI
                && !player.isSpectator() && !player.isCreative();
    }

    private Double attribute(String name) {
        IAttributeInstance instance = player.getAttributeMap().getAttributeInstanceByName(name);
        return instance == null ? null : instance.getAttributeValue();
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (session() == null) {
            statuses.refresh(null, false);
            statusDrawing.reset(null);
        }
        if (mc.player != null && event.phase == TickEvent.Phase.END) {
            trackRide(mc.player.getRidingEntity());
            java.util.List<String> pending = null;
            for (String id : registered()) {
                if (ClientSetup.LAYOUT.pending(id) && checked.add(id)) {
                    if (pending == null) pending = new java.util.ArrayList<>();
                    pending.add(id);
                }
            }
            if (pending != null && ClientSetup.files.firstNotice(pending)) {
                mc.player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(
                        "Just Some Bars: New entries waiting in /jsb > Defaults"), false);
            }
        }
        if (player != null && !current()) {
            player = null;
            registry.clearFrame();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void before(RenderGameOverlayEvent.Pre event) {
        if (event.getType() == ALL) {
            XpDrawing.clear();
            player = event.isCanceled() ? null : mc.player;
            stack = null;
            editor = ClientSetup.editor();
            layout = editor == null ? ClientSetup.LAYOUT : editor.preview();
            layout.clearFrame();
            screen = event.getResolution();
            Object identity = session();
            trackRide(current() ? player.getRidingEntity() : null);
            statusDrawing.reset(identity);
            statuses.refresh(identity, editor != null || !layout.selections.isEmpty());
            if (current() && !(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiInventory)
                    && !(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainerCreative)) {
                statuses.capture(layout);
            }
            registry.capture(layout);
            if (editor != null) {
                editor.foodClaimed(jafs != null || registry.foodClaimed());
                registry.describe(editor::describe);
                if (editor.trace() != null && !current()) registry.observe(editor.trace(), layout);
            }
            if (current()) {
                underwater = false;
                Integer breath = air.read(() -> {
                    int value = player.getAir();
                    underwater = value >= 300 && player.isInsideOfMaterial(Material.WATER);
                    return value;
                });
                Integer meal = food.read(() -> editor == null ? player.getFoodStats().getFoodLevel()
                        : editor.value(player.getFoodStats().getFoodLevel(), 20));
                stack = layout.begin(GuiIngameForge.right_height, jafs, registry.foodClaimed(), meal,
                        editor == null || breath == null ? breath : Integer.valueOf(editor.air(breath)));
                HudTrace trace = ClientSetup.trace();
                if (trace != null) {
                    boolean claimed = jafs != null || registry.foodClaimed();
                    trace.record(SurvivalLayout.MOUNT, "minecraft", Reading.ABSENT, Display.ORIGINAL,
                            HudTrace.Rule.AVAILABLE, Reason.ABSENT);
                    trace.record(SurvivalLayout.HUNGER, "minecraft", meal == null ? Reading.ABSENT
                            : Reading.resource(stack.food, 20), stack.foodOwner, HudTrace.Rule.AVAILABLE,
                            claimed ? Reason.FOOD_CLAIM : state(stack.foodOwner, meal));
                    boolean hideFull = !layout.always(SurvivalLayout.AIR);
                    trace.record(SurvivalLayout.AIR, "minecraft", breath == null ? Reading.ABSENT
                            : Reading.resource(stack.breath, 300), stack.airOwner, hideFull ? HudTrace.Rule.HIDE_FULL : HudTrace.Rule.ALWAYS,
                            stack.airOwner == Display.BARS && hideFull && stack.breath == 300 ? Reason.FULL
                                    : state(stack.airOwner, breath));
                }
            }
            return;
        }
        if (stack == null || !current()) return;
        if (event.getType() == RenderGameOverlayEvent.ElementType.HEALTHMOUNT) {
            if (!(ride instanceof EntityLivingBase) || player.getRidingEntity() != ride) return;
            EntityLivingBase living = (EntityLivingBase) ride;
            if (mount.prepare(layout, stack, event.isCanceled(),
                    () -> editor == null ? Reading.resource(living.getHealth(), living.getMaxHealth())
                            : editor.mountReading(living.getHealth(), living.getMaxHealth()),
                    value -> player.getRidingEntity() == living ? width(MeterDrawing.MOUNT, value) : 0,
                    ClientSetup.trace())) event.setCanceled(true);
        } else if (event.getType() == FOOD) {
            stack.foodPass(event.isCanceled(), GuiIngameForge.right_height);
            if (event.isCanceled() && ClientSetup.trace() != null && stack.foodOwner == Display.BARS) {
                ClientSetup.trace().result(SurvivalLayout.HUNGER, Reason.CANCELED);
            }
            if (stack.foodOwner != Display.ORIGINAL) event.setCanceled(true);
        } else if (event.getType() == AIR) {
            reserve(!event.isCanceled());
            if (event.isCanceled() && ClientSetup.trace() != null && stack.airOwner == Display.BARS) {
                ClientSetup.trace().result(SurvivalLayout.AIR, Reason.CANCELED);
            }
            if (stack.suppressAir(underwater)) {
                event.setCanceled(true);
            }
        } else if (event instanceof RenderGameOverlayEvent.Chat) {
            reserve(false);
            if (!event.isCanceled()) clearChat((RenderGameOverlayEvent.Chat) event);
        }
    }

    private static Reason state(Display owner, Integer value) {
        if (value == null) return Reason.READ_FAILED;
        if (owner == Display.HIDDEN) return Reason.HIDDEN;
        return owner == Display.ORIGINAL ? Reason.ORIGINAL : Reason.UNKNOWN;
    }

    private int width(Entry entry, Reading reading) {
        MeterPlan plan = MeterDrawing.measure(entry, reading,
                layout.presentation.get(entry.id), screen.getScaleFactor(), screen.getScaledWidth() / 2);
        stack.frame.overflow(entry.id, plan.above(), plan.below(), 0);
        if (editor != null) editor.record(entry, plan);
        return plan.outerWidth;
    }

    private void reserve(boolean airPass) {
        if (editor != null && !stack.started()) {
            if (editor.previewMount() && ride == null) {
                Reading sample = editor.mountSample();
                if (stack.previewMount(sample, () -> width(MeterDrawing.MOUNT, sample)) && ClientSetup.trace() != null) {
                    ClientSetup.trace().record(SurvivalLayout.MOUNT, "minecraft", sample,
                            Display.BARS, HudTrace.Rule.AVAILABLE, Reason.SAMPLE);
                }
            } else if (editor.previewHunger() && stack.mount() != null) {
                stack.previewFood();
                if (stack.sample(SurvivalLayout.HUNGER) && ClientSetup.trace() != null) {
                    ClientSetup.trace().result(SurvivalLayout.HUNGER, Reason.SAMPLE);
                }
            }
        }
        if (!stack.start(GuiIngameForge.left_height, GuiIngameForge.right_height,
                () -> food.read(() -> width(MeterDrawing.FOOD, Reading.resource(stack.food, 20))))) return;
        if (editor == null) registry.place(stack, row -> width(row.entry, row.reading));
        else registry.place(stack, row -> width(row.entry, row.reading), editor::sample);
        statusDrawing.place(statuses, layout, stack.frame, screen, editor, ClientSetup.trace());
        if (airPass) stack.airPass(() -> air.read(() -> width(MeterDrawing.AIR, Reading.resource(stack.breath, 300))));
        stack.finish(screen.getScaledWidth(), screen.getScaledHeight());
        GuiIngameForge.left_height = stack.frame.leftHeight();
        GuiIngameForge.right_height = stack.frame.rightHeight();
    }

    XpLevel.Placement level(FontRenderer font, String text, int width, int height) {
        if (stack == null || !current() || player.experienceLevel <= 0
                || !Integer.toString(player.experienceLevel).equals(text)
                || width != screen.getScaledWidth() || height != screen.getScaledHeight()) return null;
        reserve(false);
        return XpDrawing.place(layout, stack.frame, width, height, screen.getScaleFactor(), font, text);
    }

    int textOffset(int original, boolean message) {
        if (stack == null || !current()) return original;
        reserve(false);
        return stack.frame.textOffset(original, message, screen.getScaledHeight());
    }

    private void clearChat(RenderGameOverlayEvent.Chat chat) {
        // Preserve focused chat's native hit targets and any higher placement by another listener.
        if (mc.ingameGUI.getChatGUI().getChatOpen()) return;
        int clearance = Math.max(stack.frame.textClearance(), Math.max(GuiIngameForge.left_height, GuiIngameForge.right_height));
        chat.setPosY(Math.min(chat.getPosY(), chat.getResolution().getScaledHeight() - clearance));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void finishLayout(RenderGameOverlayEvent.Post event) {
        if (event.getType() == ALL) {
            XpDrawing.clear();
            if (stack != null && current()) reserve(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.getType() != ALL) return;
        if (stack == null || !current()) {
            registry.clearFrame();
            return;
        }
        if (clockLayout != layout || clockRevision != layout.revision()) {
            clockLayout = layout;
            clockRevision = layout.revision();
            hungerTrail = layout.effects.new Clock(SurvivalLayout.HUNGER);
            airTrail = layout.effects.new Clock(SurvivalLayout.AIR);
            mountTrail = layout.effects.new Clock(SurvivalLayout.MOUNT);
        }
        Box foodBox = stack.frame.box(SurvivalLayout.HUNGER);
        long now = System.nanoTime() / 1_000_000L;
        Object scope = session();
        Reading hunger = Reading.resource(stack.food, 20);
        Reading breath = Reading.resource(stack.breath, 300);
        MeterEffects.Frame hungerVisual = hungerTrail.sample(scope, hunger, foodBox != null
                && layout.presentation.get(SurvivalLayout.HUNGER).mode != Entry.Mode.VALUE, false, now);
        // A hidden full air row still supplies the starting level for the first underwater loss.
        MeterEffects.Frame airVisual = airTrail.sample(scope, breath, stack.airOwner == Display.BARS
                && layout.presentation.get(SurvivalLayout.AIR).mode != Entry.Mode.VALUE, false, now);
        HudTrace trace = ClientSetup.trace();
        boolean sampledMount = stack.sample(SurvivalLayout.MOUNT);
        Box mountBox = stack.frame.box(SurvivalLayout.MOUNT);
        if (mountBox == null || (!sampledMount && player.getRidingEntity() != ride)) {
            mountTrail.clear();
        } else {
            mount.draw(() -> {
                Reading value = stack.mount();
                com.mahghuuuls.justsomebars.core.Presentation.Spec spec = layout.presentation.get(SurvivalLayout.MOUNT);
                MeterEffects.Frame effects = mountTrail.sample(sampledMount ? editor : rideScope,
                        value, spec.mode != Entry.Mode.VALUE, true, now);
                MeterDrawing.draw(MeterDrawing.MOUNT, value, spec, mountBox, screen, 1, 0, effects);
            }, trace);
        }
        if (foodBox != null) {
            food.draw(() -> {
                MeterDrawing.draw(MeterDrawing.FOOD, hunger,
                        layout.presentation.get(MeterDrawing.FOOD.id), foodBox, screen, 1, 0, hungerVisual);
                if (trace != null) trace.drawn(SurvivalLayout.HUNGER);
            });
        }
        Box airBox = stack.frame.box(SurvivalLayout.AIR);
        if (airBox != null && (stack.breath < 300 || layout.always(SurvivalLayout.AIR))) {
            air.draw(() -> {
                MeterDrawing.draw(MeterDrawing.AIR, breath,
                        layout.presentation.get(MeterDrawing.AIR.id), airBox, screen, 1, 0, airVisual);
                if (trace != null) trace.drawn(SurvivalLayout.AIR);
            });
        }
        statusDrawing.draw(statuses, stack.frame, screen, trace);
        registry.draw(row -> {
            Box box = stack.frame.box(row.entry.id);
            if (box == null || row.opacity <= 0) return;
            MeterDrawing.draw(row.entry, row.reading, layout.presentation.get(row.entry.id),
                    box, screen, row.opacity, row.highlight, row.effects);
            if (trace != null) trace.drawn(row.entry.id);
        }, trace, layout);
        stack = null;
    }
}
