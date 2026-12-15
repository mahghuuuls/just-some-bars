package com.mahghuuuls.justsomebars;

import com.mahghuuuls.justsomebars.client.ClientSetup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION,
        acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*", clientSideOnly = true,
        dependencies = "after:statusworks", guiFactory = "com.mahghuuuls.justsomebars.client.EditorAccess")
public final class JustSomeBarsMod {
    @SideOnly(Side.CLIENT)
    @Mod.EventHandler
    public void initialize(FMLInitializationEvent event) {
        ClientSetup.initialize();
    }
}
