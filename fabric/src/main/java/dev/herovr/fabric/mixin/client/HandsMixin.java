package dev.herovr.fabric.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.neo.neoforge.client.event.RenderHandEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class HandsMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void herovr$hand(AbstractClientPlayer p, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (NeoForge.EVENT_BUS.post(new RenderHandEvent(hand, pose, buffers, light, partial, swing, equip, stack)).isCanceled()) ci.cancel();
    }
}
