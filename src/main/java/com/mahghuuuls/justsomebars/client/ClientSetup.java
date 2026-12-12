package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.core.HealthFrame;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import org.lwjgl.input.Keyboard;

public final class ClientSetup {
    private ClientSetup() {}

    public static void initialize() {
        HealthOverlay overlay = new HealthOverlay();
        MinecraftForge.EVENT_BUS.register(overlay);
        if (FMLLaunchHandler.isDeobfuscatedEnvironment()) {
            MinecraftForge.EVENT_BUS.register(new DevelopmentSelector(overlay));
        }
    }

    public static final class DevelopmentSelector {
        private final KeyBinding cycle = new KeyBinding("key.jsb.cycleHealth", Keyboard.KEY_NONE, "Just Some Bars");
        private final HealthOverlay overlay;
        private HealthFrame.Owner selected = HealthFrame.Owner.BARS;

        private DevelopmentSelector(HealthOverlay overlay) {
            this.overlay = overlay;
            ClientRegistry.registerKeyBinding(cycle);
        }

        @SubscribeEvent
        public void onTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            while (cycle.isPressed()) {
                switch (selected) {
                    case BARS: selected = HealthFrame.Owner.ORIGINAL; break;
                    case ORIGINAL: selected = HealthFrame.Owner.HIDDEN; break;
                    default: selected = HealthFrame.Owner.BARS;
                }
                overlay.select(selected);
            }
        }
    }
}
