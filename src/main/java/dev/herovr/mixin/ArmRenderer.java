package dev.herovr.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla only draws the empty main arm; we want either. */
@Mixin(ItemInHandRenderer.class)
public interface ArmRenderer {
    @Invoker("renderPlayerArm")
    void herovr$arm(PoseStack pose, MultiBufferSource buffers, int light, float equip, float swing, HumanoidArm arm);
}
