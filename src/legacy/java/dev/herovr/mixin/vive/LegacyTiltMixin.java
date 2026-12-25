package dev.herovr.mixin.vive;

import dev.herovr.client.swing.VrTilt;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.VRData;
import org.vivecraft.common.utils.math.Matrix4f;

/** The same as ModernTiltMixin, for Vivecraft before 1.3, which has its own matrices (rows first). */
@Mixin(value = VRData.VRDevicePose.class, remap = false)
public class LegacyTiltMixin {
    @Shadow @Final VRData data;

    @Unique
    private Quaternionf herovr$tilt() {
        var vr = ClientDataHolderVR.getInstance().vrPlayer;
        return vr == null ? null : VrTilt.of(data == vr.vrdata_world_render ? 2 : data == vr.vrdata_world_post ? 1 : data == vr.vrdata_world_pre ? 0 : -1);
    }

    @Unique
    private static Vec3 herovr$turn(Quaternionf q, Vec3 v) { return dev.herovr.client.swing.Tumble.turn(q, v); }

    @Inject(method = "getPosition", at = @At("RETURN"), cancellable = true)
    private void herovr$position(CallbackInfoReturnable<Vec3> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(VrTilt.around(q, cir.getReturnValue(), data::getHeadPivot));
    }

    @Inject(method = "getDirection", at = @At("RETURN"), cancellable = true)
    private void herovr$direction(CallbackInfoReturnable<Vec3> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(herovr$turn(q, cir.getReturnValue()));
    }

    @Inject(method = "getCustomVector", at = @At("RETURN"), cancellable = true)
    private void herovr$vector(Vec3 axis, CallbackInfoReturnable<Vec3> cir) {
        Quaternionf q = herovr$tilt();
        if (q != null) cir.setReturnValue(herovr$turn(q, cir.getReturnValue()));
    }

    @Inject(method = "getMatrix", at = @At("RETURN"), cancellable = true)
    private void herovr$matrix(CallbackInfoReturnable<Matrix4f> cir) {
        Quaternionf q = herovr$tilt();
        if (q == null) return;
        Vector3f x = q.transform(new Vector3f(1, 0, 0)), y = q.transform(new Vector3f(0, 1, 0)), z = q.transform(new Vector3f(0, 0, 1));
        cir.setReturnValue(Matrix4f.multiply(new Matrix4f(x.x, y.x, z.x, x.y, y.y, z.y, x.z, y.z, z.z), cir.getReturnValue()));
    }
}
