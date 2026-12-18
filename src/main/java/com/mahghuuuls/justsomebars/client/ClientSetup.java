package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.core.HealthFrame;
import com.mahghuuuls.justsomebars.client.editor.LayoutScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import com.mahghuuuls.justsomebars.config.HudFiles;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import com.mahghuuuls.justsomebars.core.SurvivalLayout;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import org.lwjgl.input.Keyboard;

public final class ClientSetup {
    static final SurvivalLayout LAYOUT = new SurvivalLayout();

    static HudFiles files;
    static ProviderOverlay providers;
    private static DefenseOverlay defense;

    static void inventory(com.mahghuuuls.justsomebars.core.HudTrace trace) {
        providers.inventory(trace);
        defense.inventory(trace);
    }

    private ClientSetup() {}

    public static int textOffset(int original, boolean message) {
        return providers == null ? original : providers.textOffset(original, message);
    }


    static LayoutScreen editor() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        return screen instanceof LayoutScreen ? (LayoutScreen) screen : null;
    }

    static com.mahghuuuls.justsomebars.core.HudTrace trace() {
        LayoutScreen screen = editor();
        return screen == null ? null : screen.trace();
    }

    public static SurvivalLayout currentLayout() {
        return editor() == null ? LAYOUT : editor().preview();
    }

    public static void initialize() {
        files = new HudFiles(Loader.instance().getConfigDir().toPath().resolve("justsomebars"),
                message -> LogManager.getLogger("justsomebars").warn(message));
        files.load().apply(LAYOUT);
        EditorAccess.register();
        providers = new ProviderOverlay(LAYOUT);
        HealthOverlay overlay = new HealthOverlay(providers::session);
        defense = new DefenseOverlay(LAYOUT);
        MinecraftForge.EVENT_BUS.register(overlay);
        MinecraftForge.EVENT_BUS.register(defense);
        MinecraftForge.EVENT_BUS.register(providers);
        if (FMLLaunchHandler.isDeobfuscatedEnvironment()) {
            MinecraftForge.EVENT_BUS.register(new DevelopmentSelector(overlay, defense));
        }
    }

    public static final class DevelopmentSelector {
        private final KeyBinding cycle = new KeyBinding("key.jsb.cycleHealth", Keyboard.KEY_NONE, "Just Some Bars");
        private final HealthOverlay overlay;
        private final DefenseOverlay defense;
        private final KeyBinding nativeRow = new KeyBinding("key.jsb.nativeRow", Keyboard.KEY_NONE, "Just Some Bars");
        private final KeyBinding shield = new KeyBinding("key.jsb.shield", Keyboard.KEY_NONE, "Just Some Bars");
        private final KeyBinding armor = new KeyBinding("key.jsb.armor", Keyboard.KEY_NONE, "Just Some Bars");
        private final KeyBinding toughness = new KeyBinding("key.jsb.toughness", Keyboard.KEY_NONE, "Just Some Bars");
        private HealthFrame.Owner selected = HealthFrame.Owner.BARS;

        private DevelopmentSelector(HealthOverlay overlay, DefenseOverlay defense) {
            this.overlay = overlay;
            this.defense = defense;
            ClientRegistry.registerKeyBinding(cycle);
            ClientRegistry.registerKeyBinding(nativeRow);
            ClientRegistry.registerKeyBinding(shield);
            ClientRegistry.registerKeyBinding(armor);
            ClientRegistry.registerKeyBinding(toughness);
        }

        @SubscribeEvent
        public void onTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            while (nativeRow.isPressed()) defense.toggleNative();
            while (shield.isPressed()) defense.cycleShield();
            while (armor.isPressed()) defense.toggleArmor();
            while (toughness.isPressed()) defense.toggleToughness();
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
