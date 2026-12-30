package dev.herovr.mixin;

import dev.herovr.client.wii.WiiInput;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With a Wii Remote you hit and mine what it points at, not the middle of the screen. */
@Mixin(GameRenderer.class)
public class WiiPickMixin {
    @Inject(method = "pick(F)V", at = @At("HEAD"))
    private void herovr$borrow(float partial, CallbackInfo ci) { WiiInput.borrow(); }

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void herovr$giveBack(float partial, CallbackInfo ci) { WiiInput.giveBack(); }
}
