package dev.herovr.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.herovr.HeroVR;
import dev.herovr.ability.Shadowed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * People who are shadows. There's no in between: one frame they stand there, the next there's only a soft black shape
 * of them on the ground. The shape is the outline of how they stood at that moment, blurred into a small picture that is
 * laid over the blocks.
 */
final class ShadowLooks {
    private ShadowLooks() {}

    private static final int SIZE = 128;
    /** How wide the soft edge is, and how much longer than the person their shadow is. */
    private static final float FUZZ = 0.22f, LONG = 1.25f;

    /** x and y are the lower corner of the picture, seen from whoever did it: sideways and up. */
    private record Shape(long from, ResourceLocation picture, float x, float y, float side) {}

    private static final Map<Integer, Shape> ALL = new HashMap<>();
    private static boolean busy;
    private static long swept;
    private static int made;

    static void render(RenderLivingEvent.Pre<?, ?> e) {
        if (busy) return;
        LivingEntity it = e.getEntity();
        sweep(it.level());
        Shadowed s = Shadowed.of(it);
        if (s == null) return;
        e.setCanceled(true);
        Shape shape = ALL.get(it.getId());
        if (shape == null || shape.from != s.from()) {
            if (shape != null) forget(shape);
            shape = shape(e, it, s);
            ALL.put(it.getId(), shape);
        }
        if (shape.side > 0) lay(shape, s.away(), it, it.getPosition(e.getPartialTick()), e.getPoseStack(), e.getMultiBufferSource());
    }

    private static void sweep(Level level) {
        if (ALL.isEmpty() || swept == level.getGameTime()) return;
        swept = level.getGameTime();
        ALL.entrySet().removeIf(a -> {
            if (level.getEntity(a.getKey()) instanceof LivingEntity l && Shadowed.of(l) != null) return false;
            forget(a.getValue());
            return true;
        });
    }

    private static void forget(Shape s) { if (s.side > 0) Minecraft.getInstance().getTextureManager().release(s.picture); }

    /** Draws them into a list instead of onto the screen, and makes the picture out of that. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Shape shape(RenderLivingEvent.Pre<?, ?> e, LivingEntity it, Shadowed s) {
        Outline out = new Outline(s.away());
        busy = true;
        try {
            MultiBufferSource into = t -> solid(t) ? out : NOWHERE;
            ((LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>>) (LivingEntityRenderer) e.getRenderer())
                .render(it, Mth.rotLerp(e.getPartialTick(), it.yRotO, it.getYRot()), e.getPartialTick(), new PoseStack(), into, e.getPackedLight());
        } finally {
            busy = false;
        }
        int n = out.xy.size() / 8 * 8;
        if (n == 0) return new Shape(s.from(), null, 0, 0, 0);
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
        for (int i = 0; i < n; i += 2) {
            float x = out.xy.get(i), y = out.xy.get(i + 1);
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
        }
        float side = Math.max(x1 - x0, y1 - y0) + FUZZ * 5, left = (x0 + x1 - side) / 2, low = (y0 + y1 - side) / 2, k = SIZE / side;
        float[] mask = new float[SIZE * SIZE];
        float[] q = new float[8];
        for (int i = 0; i < n; i += 8) {
            for (int j = 0; j < 8; j += 2) { q[j] = (out.xy.get(i + j) - left) * k; q[j + 1] = (out.xy.get(i + j + 1) - low) * k; }
            fill(mask, q[0], q[1], q[2], q[3], q[4], q[5]);
            fill(mask, q[0], q[1], q[4], q[5], q[6], q[7]);
        }
        int r = Math.max(1, Math.round(FUZZ * k / 2));
        for (int pass = 0; pass < 2; pass++) { mask = blur(mask, r, 1, SIZE); mask = blur(mask, r, SIZE, 1); }
        NativeImage img = new NativeImage(SIZE, SIZE, false);
        // a bit more than the blur leaves, so thin arms don't fade away
        for (int i = 0; i < mask.length; i++) img.setPixelRGBA(i % SIZE, i / SIZE, (int) (Mth.clamp(mask[i] * 1.25f, 0, 1) * 250) << 24);
        ResourceLocation id = HeroVR.id("shadow/" + made++);
        Minecraft.getInstance().getTextureManager().register(id, new Soft(img));
        return new Shape(s.from(), id, left, low, side);
    }

    /** Only bodies and what they wear: names, leashes, glints and held things (whose shapes are cut out of a square) are left out. */
    private static boolean solid(RenderType t) {
        String s = t.toString();
        return t.mode() == VertexFormat.Mode.QUADS && !s.startsWith("RenderType[text") && !s.contains("glint") && !s.contains("textures/atlas/blocks");
    }

    private static void fill(float[] mask, float ax, float ay, float bx, float by, float cx, float cy) {
        float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (Math.abs(area) < 1e-3f) return;
        int x0 = Math.max(0, (int) Math.min(ax, Math.min(bx, cx))), x1 = Math.min(SIZE - 1, (int) Math.max(ax, Math.max(bx, cx)));
        int y0 = Math.max(0, (int) Math.min(ay, Math.min(by, cy))), y1 = Math.min(SIZE - 1, (int) Math.max(ay, Math.max(by, cy)));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float px = x + 0.5f, py = y + 0.5f;
            float u = ((bx - ax) * (py - ay) - (by - ay) * (px - ax)) / area, v = ((cx - bx) * (py - by) - (cy - by) * (px - bx)) / area;
            if (u >= 0 && v >= 0 && u + v <= 1) mask[y * SIZE + x] = 1;
        }
    }

    /** Averages 2r+1 pixels along lines; step = to the next pixel, line = to the next line. */
    private static float[] blur(float[] in, int r, int step, int line) {
        float[] out = new float[in.length];
        for (int l = 0; l < SIZE; l++) {
            float sum = 0;
            for (int i = -r; i < SIZE; i++) {
                if (i + r < SIZE) sum += in[l * line + (i + r) * step];
                if (i - r - 1 >= 0) sum -= in[l * line + (i - r - 1) * step];
                if (i >= 0) out[l * line + i * step] = sum / (2 * r + 1);
            }
        }
        return out;
    }

    /** Over the ground, one block at a time, so it goes down steps instead of sticking out over them. */
    private static void lay(Shape s, float away, LivingEntity it, Vec3 at, PoseStack pose, MultiBufferSource buffers) {
        double sin = Math.sin(away), cos = Math.cos(away), x0 = 1e9, z0 = 1e9, x1 = -1e9, z1 = -1e9;
        for (int i = 0; i < 4; i++) {
            double side = s.x + (i & 1) * s.side, up = (s.y + (i >> 1) * s.side) * LONG, x = at.x + side * cos + up * sin, z = at.z - side * sin + up * cos;
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z);
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(s.picture));
        double lift = 0.012 + it.getId() % 8 * 0.0015; // two on the same spot don't flicker
        for (int bx = Mth.floor(x0); bx <= Mth.floor(x1); bx++) for (int bz = Mth.floor(z0); bz <= Mth.floor(z1); bz++) {
            double ground = ground(it.level(), bx, bz, at.y);
            if (Double.isNaN(ground)) continue;
            List<double[]> part = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                double x = bx + (i == 1 || i == 2 ? 1 : 0) - at.x, z = bz + (i > 1 ? 1 : 0) - at.z;
                part.add(new double[]{x, z, (x * cos - z * sin - s.x) / s.side, ((x * sin + z * cos) / LONG - s.y) / s.side});
            }
            for (int edge = 0; edge < 4 && !part.isEmpty(); edge++) part = cut(part, 2 + edge / 2, edge % 2 == 1);
            for (int i = 1; i + 1 < part.size(); i++) for (int k : new int[]{0, i, i + 1, i + 1}) {
                double[] v = part.get(k);
                vc.addVertex(pose.last().pose(), (float) v[0], (float) (ground - at.y + lift), (float) v[1]).setColor(-1).setUv((float) v[2], (float) v[3])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
            }
        }
    }

    /** Keeps the side of a shape where value i is at least 0, or at most 1. */
    private static List<double[]> cut(List<double[]> in, int i, boolean top) {
        List<double[]> out = new ArrayList<>();
        for (int k = 0; k < in.size(); k++) {
            double[] a = in.get(k), b = in.get((k + 1) % in.size());
            double da = top ? 1 - a[i] : a[i], db = top ? 1 - b[i] : b[i];
            if (da >= 0) out.add(a);
            if (da >= 0 != db >= 0) {
                double t = da / (da - db);
                double[] m = new double[4];
                for (int j = 0; j < 4; j++) m[j] = a[j] + (b[j] - a[j]) * t;
                out.add(m);
            }
        }
        return out;
    }

    private static double ground(Level level, int x, int z, double feet) {
        int from = Mth.floor(feet + 0.6);
        for (int y = from; y > from - 12; y--) {
            BlockPos b = new BlockPos(x, y, z);
            VoxelShape shape = level.getBlockState(b).getCollisionShape(level, b);
            if (shape.isEmpty()) continue;
            double top = y + shape.max(Direction.Axis.Y);
            return top > feet + 0.65 ? Double.NaN : top;
        }
        return Double.NaN;
    }

    /** Minecraft turns smoothing off for things like this each time they're drawn; not for these. */
    private static final class Soft extends DynamicTexture {
        Soft(NativeImage img) { super(img); }
        @Override public void setFilter(boolean blur, boolean mipmap) { super.setFilter(true, false); }
    }

    /** Remembers where corners are, seen from whoever did it. */
    private static final class Outline implements VertexConsumer {
        final List<Float> xy = new ArrayList<>();
        private final float sin, cos;

        Outline(float away) { sin = Mth.sin(away); cos = Mth.cos(away); }

        @Override public VertexConsumer addVertex(float x, float y, float z) { xy.add(x * cos - z * sin); xy.add(y); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    private static final VertexConsumer NOWHERE = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };
}
