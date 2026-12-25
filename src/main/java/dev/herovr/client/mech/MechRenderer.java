package dev.herovr.client.mech;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.entity.MechEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The empty suit that flies in and waits for you. */
public class MechRenderer extends EntityRenderer<MechEntity> {
    public MechRenderer(EntityRendererProvider.Context ctx) { super(ctx); shadowRadius = 0.5f; }

    @Override
    public void render(MechEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        double dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
        float turn = Mth.rotLerp(partial, e.yRotO, e.getYRot());
        // lying into its flight, upright when it slows down
        double ahead = -Math.sin(Math.toRadians(turn)) * dx + Math.cos(Math.toRadians(turn)) * dz;
        float lean = e.mode() == MechEntity.WAITING ? 0 : (float) Mth.clamp(ahead * 85, -35, 80);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - turn));
        pose.translate(0, 0.9, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-lean));
        pose.translate(0, -0.9, 0);
        MechLooks.standing(e.stack(), pose, buffers, light, Mth.lerp(partial, e.openLast, e.open), lean / 80);
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(MechEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
