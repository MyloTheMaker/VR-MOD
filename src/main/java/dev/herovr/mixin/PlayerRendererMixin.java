package dev.herovr.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.client.BodyMotion;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swinging players hang from their web instead of standing upright in the air. */
@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("HEAD"))
    private void herovr$hang(AbstractClientPlayer p, PoseStack pose, float bob, float bodyYaw, float partial, float scale, CallbackInfo ci) {
        Quaternionf q = BodyMotion.tilt(p, partial);
        if (q == null) return;
        pose.translate(0, 1, 0);
        pose.mulPose(q);
        pose.translate(0, -1, 0);
    }
}
