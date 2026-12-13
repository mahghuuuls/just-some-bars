package com.mahghuuuls.justsomebars.compat;

import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import zone.rong.mixinbooter.Context;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

/** Discovered by MixinBooter only. Nothing in normal mod initialization links this class. */
public final class PotionCoreLoader implements ILateMixinLoader {
    @Override public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.justsomebars.potioncore.json");
    }

    @Override public boolean shouldMixinConfigQueue(Context context) {
        return FMLLaunchHandler.side().isClient() && context.isModPresent("potioncore");
    }
}
