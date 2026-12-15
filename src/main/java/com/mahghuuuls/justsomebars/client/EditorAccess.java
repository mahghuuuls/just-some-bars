package com.mahghuuuls.justsomebars.client;

import com.mahghuuuls.justsomebars.client.editor.LayoutScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.Collections;
import java.util.Set;

public final class EditorAccess implements IModGuiFactory {
    public void initialize(Minecraft mc) {}
    public boolean hasConfigGui() { return ClientSetup.files != null; }
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() { return Collections.emptySet(); }

    public GuiScreen createConfigGui(GuiScreen parent) {
        return open(parent, false);
    }

    static java.util.function.Consumer<String> clipboard = text -> java.awt.Toolkit.getDefaultToolkit()
            .getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(text), null);

    private static LayoutScreen open(GuiScreen parent, boolean diagnostics) {
        return new LayoutScreen(parent, ClientSetup.files, ClientSetup.LAYOUT, diagnostics, ClientSetup.providers.registered(),
                clipboard, ClientSetup::inventory, ClientSetup.providers.statuses);
    }

    static void register() {
        OpenCommand command = new OpenCommand();
        ClientRegistry.registerKeyBinding(command.key);
        ClientCommandHandler.instance.registerCommand(command);
        MinecraftForge.EVENT_BUS.register(command);
    }

    public static final class OpenCommand extends CommandBase {
        private final KeyBinding key = new KeyBinding("Edit HUD layout", Keyboard.KEY_NONE, "Just Some Bars");
        private boolean pending, diagnostics, statuses;

        @Override public String getName() { return "jsb"; }
        @Override public String getUsage(ICommandSender sender) { return "/jsb [diagnostics|statusworks]"; }
        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override
        public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws WrongUsageException {
            if (args.length > 1 || args.length == 1 && !"diagnostics".equalsIgnoreCase(args[0])
                    && !"statusworks".equalsIgnoreCase(args[0])) {
                throw new WrongUsageException(getUsage(sender));
            }
            pending = true;
            statuses = args.length == 1 && "statusworks".equalsIgnoreCase(args[0]);
            diagnostics = args.length == 1 && !statuses;
        }

        // GuiChat closes itself after command dispatch.
        @SubscribeEvent
        public void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getMinecraft();
            while (key.isPressed()) if (mc.currentScreen == null) pending = true;
            if (!pending) return;
            pending = false;
            if (mc.player != null) {
                LayoutScreen screen = open(null, diagnostics);
                mc.displayGuiScreen(screen);
                if (statuses) screen.openStatuses();
            }
            diagnostics = statuses = false;
        }
    }
}
