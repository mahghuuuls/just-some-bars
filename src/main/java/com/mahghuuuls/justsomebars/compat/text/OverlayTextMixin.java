package com.mahghuuuls.justsomebars.compat.text;

import com.mahghuuuls.justsomebars.client.ClientSetup;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Only adjust Forge's bottom offsets. Retain the original font, message, opacity and lifetime. */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class OverlayTextMixin {
    @ModifyConstant(method = "renderToolHighlight", constant = @Constant(intValue = 59), require = 0, allow = 1)
    private int jsb$itemOffset(int original) {
        return ClientSetup.textOffset(original, false);
    }

    @ModifyConstant(method = "renderRecordOverlay", constant = @Constant(intValue = 68), require = 0, allow = 1)
    private int jsb$messageOffset(int original) {
        return ClientSetup.textOffset(original, true);
    }
}
