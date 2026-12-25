package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.herovr.ability.Shadowed;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** People who are shadows: first they go black, then they fall over and are flat on the ground, and the same backwards. */
final class ShadowLooks {
    private ShadowLooks() {}

    private static boolean busy;

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void render(RenderLivingEvent.Pre<?, ?> e) {
        if (busy) return;
        LivingEntity it = e.getEntity();
        Shadowed s = Shadowed.of(it);
        if (s == null) return;
        e.setCanceled(true);
        float k = s.amount(it.level().getGameTime() + (double) e.getPartialTick()), light = 1 - Mth.clamp(k * 2.4f, 0, 1), fall = Mth.clamp((k - 0.35f) / 0.65f, 0, 1);
        fall = fall * fall;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        // flat seen from the front, then tipped over backwards, away from whoever did it
        pose.translate(0, 0.02 * fall, 0);
        pose.mulPose(Axis.YP.rotation(s.away()));
        pose.mulPose(Axis.XP.rotationDegrees(90 * fall));
        pose.scale(1 + 0.12f * fall, 1 + 0.25f * fall, Mth.lerp(Math.min(1, fall * 1.4f), 1, 0.012f));
        pose.mulPose(Axis.YP.rotation(-s.away()));
        MultiBufferSource buffers = e.getMultiBufferSource();
        busy = true;
        try {
            ((LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>>) (LivingEntityRenderer) e.getRenderer())
                .render(it, Mth.rotLerp(e.getPartialTick(), it.yRotO, it.getYRot()), e.getPartialTick(), pose, t -> new Dark(buffers.getBuffer(t), light), e.getPackedLight());
        } finally {
            busy = false;
            pose.popPose();
        }
    }

    /** Whatever is drawn through it comes out darker; at 0 it's black. */
    record Dark(VertexConsumer to, float light) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor((int) (r * light), (int) (g * light), (int) (b * light), a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(OverlayTexture.NO_OVERLAY & 0xFFFF, OverlayTexture.NO_OVERLAY >> 16); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }
}
