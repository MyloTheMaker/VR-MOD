package dev.herovr.neo.neoforge.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.neo.bus.api.Event;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

public class RenderLivingEvent<T extends LivingEntity, M extends EntityModel<T>> extends Event {
    private final LivingEntity entity;
    private final LivingEntityRenderer<T, M> renderer;
    private final float partial;
    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final int light;
    private RenderLivingEvent(LivingEntity e, LivingEntityRenderer<T, M> r, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        entity = e; renderer = r; this.partial = partial; this.pose = pose; this.buffers = buffers; this.light = light;
    }
    public LivingEntity getEntity() { return entity; }
    public LivingEntityRenderer<T, M> getRenderer() { return renderer; }
    public float getPartialTick() { return partial; }
    public PoseStack getPoseStack() { return pose; }
    public MultiBufferSource getMultiBufferSource() { return buffers; }
    public int getPackedLight() { return light; }
    public static final class Pre<T extends LivingEntity, M extends EntityModel<T>> extends RenderLivingEvent<T, M> {
        public Pre(LivingEntity e, LivingEntityRenderer<T, M> r, float partial, PoseStack pose, MultiBufferSource buffers, int light) { super(e, r, partial, pose, buffers, light); }
    }
}
