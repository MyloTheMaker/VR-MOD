package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.entity.ShieldEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** The thrown shield: flat and spinning. */
public class ShieldRenderer extends EntityRenderer<ShieldEntity> {
    public ShieldRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(ShieldEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.15, 0);
        pose.mulPose(Axis.YP.rotationDegrees((e.tickCount + partial) * 48));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.translate(0, -2 / 16f, 3.6f / 16f); // its middle, see models/worn/ricochet_shield.json
        GearRender.drawFlying(e.getItem(), pose, buffers, light);
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ShieldEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
