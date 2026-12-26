package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.ability.Infected;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** A creature with a symbiote on it is drawn as it is, but dipped in the slime's color, which never quite keeps still. */
final class InfectedLooks {
    private InfectedLooks() {}

    private static boolean busy;

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void render(RenderLivingEvent.Pre<?, ?> e) {
        if (busy || e.isCanceled()) return;
        LivingEntity it = e.getEntity();
        Infected i = Infected.of(it);
        if (i == null || i.color() < 0) return;
        e.setCanceled(true);
        busy = true;
        PoseStack pose = e.getPoseStack();
        float t = it.tickCount + e.getPartialTick(), swell = 1.04f + 0.025f * Mth.sin(t * 0.21f);
        MultiBufferSource real = e.getMultiBufferSource();
        pose.pushPose();
        pose.scale(swell, 1.02f + 0.02f * Mth.sin(t * 0.21f + 2), swell);
        try {
            ((LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>>) (LivingEntityRenderer) e.getRenderer())
                .render(it, Mth.rotLerp(e.getPartialTick(), it.yRotO, it.getYRot()), e.getPartialTick(), pose, type -> new Dipped(real.getBuffer(type), i.color(), t), e.getPackedLight());
        } finally {
            busy = false;
            pose.popPose();
        }
    }

    private static final class Dipped implements VertexConsumer {
        private final VertexConsumer to;
        private final int color;
        private final float t;
        private float shine = 1;

        Dipped(VertexConsumer to, int color, float t) { this.to = to; this.color = color; this.t = t; }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            shine = 1.35f + 0.55f * Mth.sin(t * 0.16f + x * 3 + y * 5 + z * 3); // it crawls
            to.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            to.setColor(dip(r, color >> 16 & 255), dip(g, color >> 8 & 255), dip(b, color & 255), a);
            return this;
        }

        private int dip(int was, int slime) { return Math.min(255, (int) (was * (0.1f + slime / 255f * 0.95f) * shine)); }

        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }
}
