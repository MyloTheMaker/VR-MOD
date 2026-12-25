package dev.herovr.mixin;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.BodyMotion;
import dev.herovr.gear.Side;
import dev.herovr.vr.VR;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arms do what the powers do: up a web (legs trailing), out to aim, in front with a shield. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void herovr$reach(LivingEntity e, float limb, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        // age 0 = the arm in first person, which has its own movements
        if (!(e instanceof Player p) || age == 0 || VR.isVR(p)) return;
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        boolean any = false, hanging = false;
        for (Side side : Side.values()) {
            ModelPart arm = side == Side.LEFT ? m.leftArm : m.rightArm;
            float in = side == Side.LEFT ? 1 : -1;
            Ability a = BodyMotion.holding(p, side);
            if (BodyMotion.line(p, side) != null && !p.onGround()) {
                arm.xRot = -3.05f; arm.yRot = 0; arm.zRot = 0;
                hanging = true;
            } else if (a == Abilities.SHIELD_THROW) { // guarding
                arm.xRot = -1.25f; arm.yRot = 0.55f * in; arm.zRot = 0;
            } else if (a == Abilities.REPULSOR_THRUST) { // palms down and out
                arm.xRot = 0.25f; arm.yRot = 0; arm.zRot = -0.35f * in;
            } else if (a != null) { // reaching where they look
                arm.xRot = m.head.xRot - 1.5708f; arm.yRot = m.head.yRot; arm.zRot = 0;
            } else continue;
            any = true;
        }
        if (!any) return;
        if (hanging) {
            m.leftLeg.xRot = 0.55f + Mth.sin(age * 0.12f) * 0.08f;
            m.rightLeg.xRot = -0.35f + Mth.cos(age * 0.12f) * 0.08f;
        }
        leftSleeve.copyFrom(m.leftArm);
        rightSleeve.copyFrom(m.rightArm);
        leftPants.copyFrom(m.leftLeg);
        rightPants.copyFrom(m.rightLeg);
    }
}
