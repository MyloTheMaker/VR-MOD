package dev.herovr.client.magic;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.client.Beams;
import dev.herovr.magic.Pattern;
import dev.herovr.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The sigil of a spell somebody just cast, hanging in the air for a moment. Everyone sees it, also the ones people drew themselves. */
public final class Runes {
    private Runes() {}

    private static final int LIFE = 20;

    private static final class Rune { Net.Rune r; double[][] shape; int age; }

    private static final List<Rune> ALL = new ArrayList<>();

    public static void add(Net.Rune r) {
        if (r.shape().length != Pattern.PACKED) return;
        Rune x = new Rune();
        x.r = r;
        x.shape = Pattern.unpack(r.shape());
        ALL.add(x);
        if (ALL.size() > 20) ALL.remove(0);
    }

    public static void tick() { ALL.removeIf(r -> ++r.age >= LIFE); }
    public static void clear() { ALL.clear(); }

    public static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        for (Rune x : ALL) {
            float t = (x.age + partial) / LIFE, grow = 1 - (float) Math.pow(1 - Math.min(1, t * 2.5), 3), left = Math.min(1, (1 - t) * 2);
            if (left <= 0) continue;
            Vec3 n = x.r.facing().normalize(), r = n.cross(Math.abs(n.y) > 0.98 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0)).normalize(), u = r.cross(n);
            double size = x.r.size() * (0.55 + 0.45 * grow) * (1 + t * 0.25);
            float w = (float) (x.r.size() * 0.014);
            int soft = (int) (90 * left) << 24 | x.r.color(), hard = (int) (240 * left) << 24 | 0xFFFFFF, rim = (int) (170 * left) << 24 | x.r.color();
            Vec3 last = null;
            for (double[] q : x.shape) {
                Vec3 now = x.r.at().add(r.scale(q[0] * size)).add(u.scale(q[1] * size));
                if (last != null) { Beams.ribbon(buffers, pose, camera, last, now, w * 3, soft); Beams.ribbon(buffers, pose, camera, last, now, w, hard); }
                last = now;
            }
            // two rings with marks between them, turning
            for (int k = 0; k < 2; k++) {
                double q = size * (k == 0 ? 0.86 : 1), turn = t * (k == 0 ? 1.2 : -0.8);
                for (int i = 0; i < 32; i++) Beams.ribbon(buffers, pose, camera, round(x.r.at(), r, u, i / 32.0, q, turn), round(x.r.at(), r, u, (i + 1) / 32.0, q, turn), w * 0.9f, rim);
            }
            for (int i = 0; i < 12; i++) Beams.ribbon(buffers, pose, camera, round(x.r.at(), r, u, i / 12.0, size * 0.86, t), round(x.r.at(), r, u, i / 12.0 + (i % 3 == 0 ? 0 : 0.02), size, t), w * 0.9f, rim);
        }
    }

    private static Vec3 round(Vec3 c, Vec3 r, Vec3 u, double part, double q, double turn) { double a = part * Math.PI * 2 + turn; return c.add(r.scale(Math.cos(a) * q)).add(u.scale(Math.sin(a) * q)); }
}
