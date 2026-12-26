package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.entity.MjolnirEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Mjölnir turning over in the air, or standing on its head on the ground with the handle up. */
public class MjolnirRenderer extends EntityRenderer<MjolnirEntity> {
    public MjolnirRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(MjolnirEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (e.tickCount < 6 && !e.lies() && entityRenderDispatcher.camera != null && entityRenderDispatcher.camera.getPosition().distanceToSqr(e.position()) < 7 && e.mode() == MjolnirEntity.FLY) return; // not right in the thrower's face
        Vec3 v = e.getDeltaMovement();
        pose.pushPose();
        if (e.lies()) {
            pose.translate(0, 0.32, 0);
            pose.mulPose(Axis.YP.rotationDegrees(e.getId() * 47 % 360));
            pose.mulPose(Axis.XP.rotationDegrees(-90)); // its far end is -Z, and that goes down
            pose.mulPose(Axis.YP.rotationDegrees(7));
            pose.scale(1.15f, 1.15f, 1.15f);
        } else {
            pose.translate(0, 0.35, 0);
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(v.x, v.z)) + 180));
            pose.mulPose(Axis.XP.rotationDegrees(-(e.tickCount + partial) * 48));
        }
        pose.translate(0, 5.4 / 16f, 7 / 16f); // round the middle of its head, see models/worn/mjolnir.json
        GearRender.bare(e.getItem(), pose, buffers, light);
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(MjolnirEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
