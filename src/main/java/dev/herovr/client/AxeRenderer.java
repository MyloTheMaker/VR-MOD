package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.entity.AxeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The thrown axe: end over end, or stuck where it hit. */
public class AxeRenderer extends EntityRenderer<AxeEntity> {
    public AxeRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(AxeEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 v = e.getDeltaMovement();
        pose.pushPose();
        pose.translate(0, 0.35, 0);
        pose.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(v.x, v.z)) + 180));
        pose.mulPose(Axis.XP.rotationDegrees(e.stuck() ? -50 : -(e.tickCount + partial) * 42));
        pose.translate(0, 5.4 / 16f, 2 / 16f); // round its middle, see models/worn/storm_axe.json
        GearRender.bare(e.getItem(), pose, buffers, light);
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(AxeEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
