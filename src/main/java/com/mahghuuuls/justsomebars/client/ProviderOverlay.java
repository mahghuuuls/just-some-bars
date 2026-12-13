package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.api.v1.Entry;
import com.mahghuuuls.justsomebars.client.render.ProviderDrawing;
import com.mahghuuuls.justsomebars.core.ProviderRegistry;
import com.mahghuuuls.justsomebars.core.ProviderRow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

import static net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL;

public final class ProviderOverlay {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ProviderRegistry registry = new ProviderRegistry(this::current, this::attribute,
            (message, cause) -> LogManager.getLogger("justsomebars").warn(message, cause),
            this::session, () -> System.nanoTime() / 1_000_000L);
    private Object token;
    private EntityPlayerSP sessionPlayer;
    private WorldClient world;
    private NetHandlerPlayClient connection;
    private EntityPlayerSP player;

    ProviderOverlay() {
        registry.start();
        ((IReloadableResourceManager) mc.getResourceManager())
                .registerReloadListener(manager -> ProviderDrawing.invalidate());
    }

    // A GUI toggle never resets replay protection. A new player, world or connection always does.
    private Object session() {
        if (sessionPlayer != mc.player || world != mc.world || connection != mc.getConnection()) {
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
        session();
        if (player != null && !current()) {
            player = null;
            registry.clearFrame();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void before(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != ALL) return;
        player = event.isCanceled() ? null : mc.player;
        registry.capture();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.getType() == ALL) registry.draw(row -> draw(row, event.getResolution()));
    }

    private void draw(ProviderRow row, ScaledResolution resolution) {
        boolean left = row.entry.side == Entry.Side.LEFT;
        int x = resolution.getScaledWidth() / 2 - (left ? 91 : 0);
        int top = resolution.getScaledHeight() - (left ? GuiIngameForge.left_height : GuiIngameForge.right_height) - 3;
        if (row.opacity > 0) ProviderDrawing.draw(row, x, top, resolution.getScaleFactor());
        if (left) GuiIngameForge.left_height += 13;
        else GuiIngameForge.right_height += 13;
    }
}
