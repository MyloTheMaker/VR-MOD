package dev.herovr.mixin.vive;

import dev.herovr.client.swing.VrTilt;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.VRData;

/** Leaning and flipping (Tumble) in Vivecraft 1.3 and newer: everything tracked turns together. */
@Mixin(value = VRData.VRDevicePose.class, remap = false)
public class ModernTiltMixin {
    @Shadow @Final private VRData data;

    @Unique
    private Quaternionf herovr$tilt() {
        var vr = ClientDataHolderVR.getInstance().vrPlayer;
        return vr == null ? null : VrTilt.of(data == vr.vrdata_world_render ? 2 : data == vr.vrdata_world_post ? 1 : data == vr.vrdata_world_pre ? 0 : -1);
    }

    @Inject(method = "getPosition", at = @At("RETURN"), cancellable = true)
    private void herovr$position(CallbackInfoReturnable<Vec3> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(VrTilt.around(q, cir.getReturnValue(), data::getHeadPivot));
    }

    @Inject(method = "getDirection", at = @At("RETURN"), cancellable = true)
    private void herovr$direction(CallbackInfoReturnable<Vector3f> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(q.transform(new Vector3f(cir.getReturnValue())));
    }

    @Inject(method = "getCustomVector", at = @At("RETURN"), cancellable = true)
    private void herovr$vector(Vector3fc axis, CallbackInfoReturnable<Vector3f> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(q.transform(new Vector3f(cir.getReturnValue())));
    }

    @Inject(method = "getMatrix", at = @At("RETURN"), cancellable = true)
    private void herovr$matrix(CallbackInfoReturnable<Matrix4f> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(new Matrix4f().rotation(q).mul(cir.getReturnValue()));
    }
}
