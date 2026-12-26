package dev.herovr.mixin;

import dev.herovr.client.anim.Anims;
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

/** Ability animations on the player model, see client/anim/Anims. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void herovr$reach(LivingEntity e, float limb, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        // age 0 = the arm in first person, which has its own movements
        if (!(e instanceof Player p) || age == 0) return;
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        if (dev.herovr.client.mech.MechLooks.fills(p)) // the game shows them again before every drawing
            for (ModelPart part : new ModelPart[]{m.body, m.jacket, m.leftArm, m.rightArm, m.leftLeg, m.rightLeg, leftSleeve, rightSleeve, leftPants, rightPants}) part.visible = false;
        if (!Anims.applies(p)) return;
        if (!Anims.pose(m, p, age)) return;
        leftSleeve.copyFrom(m.leftArm);
        rightSleeve.copyFrom(m.rightArm);
        leftPants.copyFrom(m.leftLeg);
        rightPants.copyFrom(m.rightLeg);
    }
}
