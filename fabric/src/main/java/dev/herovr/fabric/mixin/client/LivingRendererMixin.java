package dev.herovr.fabric.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.neo.neoforge.client.event.RenderLivingEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class LivingRendererMixin {
    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void herovr$render(LivingEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (NeoForge.EVENT_BUS.post(new RenderLivingEvent.Pre(e, (LivingEntityRenderer) (Object) this, partial, pose, buffers, light)).isCanceled()) ci.cancel();
    }
}
