package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.entity.Bouncer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

/** Fire is a picture that always faces you; the disc and the cap spin. */
public class BouncerRenderer extends EntityRenderer<Bouncer> {
    static final ModelResourceLocation DISC = ModelResourceLocation.standalone(HeroVR.id("worn/spin_disc_part"));
    private final ThrownItemRenderer<Bouncer> fire;

    public BouncerRenderer(EntityRendererProvider.Context ctx) { super(ctx); fire = new ThrownItemRenderer<>(ctx, 0.9f, true); }

    @Override
    public void render(Bouncer e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (e.kind() == Bouncer.Kind.FIRE) { fire.render(e, yaw, partial, pose, buffers, LightTexture.FULL_BRIGHT); return; }
        pose.pushPose();
        pose.translate(0, 0.15, 0);
        pose.mulPose(Axis.YP.rotationDegrees((e.tickCount + partial) * 52));
        if (e.kind() == Bouncer.Kind.DISC) {
            pose.mulPose(Axis.XP.rotationDegrees(90));
            GearRender.draw(e.getItem(), DISC, pose, buffers, light);
        } else {
            pose.translate(0, -3.4 / 16, 0);
            GearRender.bare(e.getItem(), pose, buffers, light);
        }
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(Bouncer e) { return TextureAtlas.LOCATION_BLOCKS; }
}
