package dev.herovr.mixin;

import dev.herovr.client.BodyMotion;
import dev.herovr.gear.Side;
import dev.herovr.vr.VR;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The arm holding a web reaches up it, and the legs trail. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void herovr$reach(LivingEntity e, float limb, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (!(e instanceof Player p) || p.onGround()) return;
        boolean left = BodyMotion.line(p, Side.LEFT) != null, right = BodyMotion.line(p, Side.RIGHT) != null;
        if ((!left && !right) || VR.isVR(p)) return;
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        if (left) { m.leftArm.xRot = -3.05f; m.leftArm.yRot = 0; m.leftArm.zRot = 0; }
        if (right) { m.rightArm.xRot = -3.05f; m.rightArm.yRot = 0; m.rightArm.zRot = 0; }
        m.leftLeg.xRot = 0.55f;
        m.rightLeg.xRot = -0.35f;
        leftSleeve.copyFrom(m.leftArm);
        rightSleeve.copyFrom(m.rightArm);
        leftPants.copyFrom(m.leftLeg);
        rightPants.copyFrom(m.rightLeg);
    }
}
