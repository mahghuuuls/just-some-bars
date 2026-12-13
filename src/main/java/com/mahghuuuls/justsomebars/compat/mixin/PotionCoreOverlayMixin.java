package com.mahghuuuls.justsomebars.compat.mixin;

import com.mahghuuuls.justsomebars.client.integration.PotionCoreOverlay;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Potion Core 1.9: a single Pre read and three Post reads. Only change the returned HUD sample. */
@Pseudo
@Mixin(targets = "com.tmtravlr.potioncore.PotionCoreEventHandlerClient", remap = false)
public abstract class PotionCoreOverlayMixin {
    @Redirect(method = {"renderOverlaysPre", "renderOverlaysPost"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;getAttributeValue()D"))
    private static double jsb$overlayDev(IAttributeInstance instance) {
        return PotionCoreOverlay.sample(instance);
    }

    @Redirect(method = {"renderOverlaysPre", "renderOverlaysPost"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;func_111126_e()D"))
    private static double jsb$overlaySrg(IAttributeInstance instance) {
        return PotionCoreOverlay.sample(instance);
    }
}
