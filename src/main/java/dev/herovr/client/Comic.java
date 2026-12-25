package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.HeroConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Hits written out, like in a comic: a word on a jagged star that pops up where it landed. */
final class Comic {
    private Comic() {}

    private static final String[] SMALL = {"BAP!", "POW!", "BIFF!", "THWIP!", "SMACK!", "WHAP!"}, BIG = {"BAM!", "WHAM!", "KAPOW!", "BOOM!", "CRASH!", "KRAK!"};
    private static final int LIFE = 17;

    private static final class Word { Vec3 at; String text; int color, age; float size, tilt; int seed; }

    private static final List<Word> ALL = new ArrayList<>();
    private static final Random RANDOM = new Random();

    static void add(Vec3 at, int color, float damage) {
        if (!HeroConfig.WORDS.get()) return;
        Word w = new Word();
        boolean big = damage >= 9;
        w.text = (big ? BIG : SMALL)[RANDOM.nextInt(6)];
        w.at = at.add(RANDOM.nextGaussian() * 0.25, 0.25 + RANDOM.nextDouble() * 0.3, RANDOM.nextGaussian() * 0.25);
        w.color = color;
        w.size = big ? 1.45f : 1;
        w.tilt = (RANDOM.nextFloat() - 0.5f) * 0.5f;
        w.seed = RANDOM.nextInt(1000);
        ALL.add(w);
        if (ALL.size() > 24) ALL.remove(0);
    }

    static void tick() { ALL.removeIf(w -> ++w.age >= LIFE); }
    static void clear() { ALL.clear(); }

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        var font = Minecraft.getInstance().font;
        for (Word w : ALL) {
            float t = w.age + partial, in = Math.min(1, t / 3), pop = in < 1 ? in * 1.25f : 1 + 0.25f * Math.max(0, 1 - (t - 3) / 2.5f), out = Math.min(1, (LIFE - t) / 4);
            if (out <= 0) continue;
            Vec3 to = w.at.add(0, t * 0.02, 0).subtract(camera.getPosition());
            double d = to.length();
            if (d > 40 || d < 0.5) continue;
            // a bit towards you, so whoever got hit doesn't cover it; and not tiny from afar
            to = to.scale((d - Math.min(0.7, d * 0.3)) / d);
            float s = 0.03f * w.size * pop * out * (float) Math.clamp(d / 7, 0.55, 2.2);
            pose.pushPose();
            pose.translate(to.x, to.y, to.z);
            pose.mulPose(camera.rotation());
            pose.mulPose(new org.joml.Quaternionf().rotationZ(w.tilt));
            pose.scale(s, -s, s);
            float half = font.width(w.text) / 2f;
            star(buffers.getBuffer(RenderType.debugQuads()), pose, half + 9, 13, 0xFF14161C, w.seed, -0.6f);
            star(buffers.getBuffer(RenderType.debugQuads()), pose, half + 6.5f, 10.5f, 0xFF000000 | w.color, w.seed, -0.3f);
            FormattedCharSequence text = Component.literal(w.text).withStyle(Style.EMPTY.withBold(true)).getVisualOrderText();
            font.drawInBatch8xOutline(text, -font.width(text) / 2f, -4, 0xFFFFFFFF, 0xFF14161C, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    private static void star(VertexConsumer vc, PoseStack pose, float w, float h, int color, int seed, float z) {
        Matrix4f m = pose.last().pose();
        int n = 22;
        float[][] v = new float[n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, k = i % 2 == 0 ? 1.08 + 0.32 * Math.abs(Math.sin(seed + i * 7.3)) : 0.78;
            v[i] = new float[]{(float) (Math.cos(a) * w * k), (float) (Math.sin(a) * h * k)};
        }
        for (int i = 0; i < n; i += 2) {
            float[] a = v[(i + n - 1) % n], b = v[i], c = v[i + 1];
            for (float[] p : new float[][]{{0, 0}, a, b, c}) vc.addVertex(m, p[0], p[1], z).setColor(color);
        }
    }
}
