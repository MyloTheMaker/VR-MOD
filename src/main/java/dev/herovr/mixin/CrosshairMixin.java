package dev.herovr.mixin;

import dev.herovr.client.wii.Wii;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wii Remotes have their own dots. */
@Mixin(Gui.class)
public class CrosshairMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void herovr$none(GuiGraphics g, DeltaTracker time, CallbackInfo ci) { if (Wii.playing()) ci.cancel(); }
}
