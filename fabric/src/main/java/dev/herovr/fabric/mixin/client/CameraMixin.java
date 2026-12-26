package dev.herovr.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.herovr.neo.neoforge.client.event.ViewportEvent;
import dev.herovr.neo.neoforge.common.NeoForge;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public class CameraMixin {
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow private float partialTickTime;
    @Unique private float herovr$roll;

    @WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 0))
    private void herovr$angles(Camera me, float yaw, float pitch, Operation<Void> set) {
        var e = NeoForge.EVENT_BUS.post(new ViewportEvent.ComputeCameraAngles(me, partialTickTime, yaw, pitch, 0));
        set.call(me, e.getYaw(), e.getPitch());
        herovr$lean(e.getRoll());
    }

    /** Looking at yourself from the front. */
    @WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private void herovr$front(Camera me, float yaw, float pitch, Operation<Void> set) {
        set.call(me, yaw, pitch);
        herovr$lean(-herovr$roll);
    }

    @Unique
    private void herovr$lean(float roll) {
        herovr$roll = roll;
        if (roll == 0) return;
        rotation.rotationYXZ((float) Math.PI - yRot * Mth.DEG_TO_RAD, -xRot * Mth.DEG_TO_RAD, -roll * Mth.DEG_TO_RAD);
        rotation.transform(0, 0, -1, forwards);
        rotation.transform(0, 1, 0, up);
        rotation.transform(-1, 0, 0, left);
    }
}
