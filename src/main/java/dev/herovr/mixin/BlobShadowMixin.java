package dev.herovr.mixin;

import dev.herovr.ability.Shadowed;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Someone who is a shadow doesn't have a round one under their feet as well. */
@Mixin(EntityRenderer.class)
public class BlobShadowMixin {
    @Inject(method = "getShadowRadius", at = @At("HEAD"), cancellable = true)
    private void herovr$none(Entity e, CallbackInfoReturnable<Float> cir) {
        if (Shadowed.of(e) != null) cir.setReturnValue(0f);
    }
}
