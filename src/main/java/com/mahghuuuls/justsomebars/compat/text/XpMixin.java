package com.mahghuuuls.justsomebars.compat.text;

import com.mahghuuuls.justsomebars.client.XpDrawing;
import net.minecraft.client.gui.FontRenderer;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class XpMixin {
    @Redirect(method = "renderExperience(II)V", require = 0,
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=expLevel")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I"))
    private int jsb$stroke0(FontRenderer font, String text, int x, int y, int color, int width, int height) {
        return this instanceof XpDrawing.Installed ? XpDrawing.stroke(font, text, x, y, color, width, height)
                : font.drawString(text, x, y, color);
    }

    @Redirect(method = "renderExperience(II)V", require = 0,
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=expLevel")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;func_78276_b(Ljava/lang/String;III)I"))
    private int jsb$stroke1(FontRenderer font, String text, int x, int y, int color, int width, int height) {
        return this instanceof XpDrawing.Installed ? XpDrawing.stroke(font, text, x, y, color, width, height)
                : font.drawString(text, x, y, color);
    }
}
