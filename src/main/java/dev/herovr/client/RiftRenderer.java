package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.entity.Rift;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** A dark hole with arms of light turning into it, and a ragged, sparking edge. */
public class RiftRenderer extends EntityRenderer<Rift> {
    public RiftRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    private static final int N = 36;

    @Override
    public void render(Rift e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = e.tickCount + partial, grow = Mth.clamp(age / 8, 0.02f, 1);
        grow = 1 - (1 - grow) * (1 - grow);
        Vec3 f = e.facing(), r = f.cross(Math.abs(f.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0)).normalize(), u = r.cross(f);
        int c = e.color(), deep = 0xF0000000 | (c >> 16 & 255) / 9 << 16 | (c >> 8 & 255) / 9 << 8 | (c & 255) / 9;
        pose.pushPose();
        pose.translate(0, Rift.RADIUS, 0);
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        double full = Rift.RADIUS * grow;
        for (int i = 0; i < N; i += 2) quad(vc, m, deep, Vec3.ZERO, at(r, u, i, full * 0.97), at(r, u, i + 1, full * 0.97), at(r, u, i + 2, full * 0.97));
        // spiral arms, a hair in front of the dark on both sides
        for (int side = -1; side <= 1; side += 2) for (int arm = 0; arm < 5; arm++) for (int k = 0; k < 10; k++) {
            double a0 = arm * N / 5.0 + k * 1.7 - age * 0.45, d0 = full * (0.95 - k * 0.09), d1 = full * (0.95 - (k + 1) * 0.09), w = 0.07 * (1 - k / 11.0);
            Vec3 off = f.scale(0.012 * side);
            int alpha = (int) (200 * (1 - k / 11f)) << 24;
            quad(vc, m, alpha | c, at(r, u, a0, d0 + w).add(off), at(r, u, a0, d0 - w).add(off), at(r, u, a0 + 1.7, d1 - w).add(off), at(r, u, a0 + 1.7, d1 + w).add(off));
        }
        for (int i = 0; i < N; i++) {
            double x = 0.045 + 0.05 * Math.abs(Math.sin(i * 2.4 + age * 0.35)), y = 0.045 + 0.05 * Math.abs(Math.sin((i + 1) % N * 2.4 + age * 0.35));
            quad(vc, m, 0xF0000000 | c, at(r, u, i, full - 0.03), at(r, u, i, full + x), at(r, u, i + 1, full + y), at(r, u, i + 1, full - 0.03));
            quad(vc, m, 0xF0FFFFFF, at(r, u, i, full - 0.03).add(f.scale(0.014)), at(r, u, i, full + 0.012).add(f.scale(0.014)), at(r, u, i + 1, full + 0.012).add(f.scale(0.014)), at(r, u, i + 1, full - 0.03).add(f.scale(0.014)));
        }
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    private static Vec3 at(Vec3 r, Vec3 u, double i, double d) { double a = i * Math.PI * 2 / N; return r.scale(Math.cos(a) * d).add(u.scale(Math.sin(a) * d)); }

    private static void quad(VertexConsumer vc, Matrix4f m, int color, Vec3... v) { for (Vec3 p : v) vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(color); }

    @Override
    public ResourceLocation getTextureLocation(Rift e) { return TextureAtlas.LOCATION_BLOCKS; }
}
