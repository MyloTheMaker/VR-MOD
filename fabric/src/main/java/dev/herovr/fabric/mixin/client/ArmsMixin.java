package dev.herovr.fabric.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.neo.neoforge.client.event.RenderArmEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public class ArmsMixin {
    @Inject(method = "renderRightHand", at = @At("HEAD"))
    private void herovr$right(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, CallbackInfo ci) { NeoForge.EVENT_BUS.post(new RenderArmEvent(pose, buffers, light, p, HumanoidArm.RIGHT)); }

    @Inject(method = "renderLeftHand", at = @At("HEAD"))
    private void herovr$left(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, CallbackInfo ci) { NeoForge.EVENT_BUS.post(new RenderArmEvent(pose, buffers, light, p, HumanoidArm.LEFT)); }
}
