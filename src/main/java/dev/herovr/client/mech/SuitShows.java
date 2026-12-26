package dev.herovr.client.mech;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.client.Beams;
import dev.herovr.client.VRClient;
import dev.herovr.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Slimy tendrils and crystals out of the ground. */
public final class SuitShows {
    private SuitShows() {}

    private static final int SPIKE = 44;
    private static final class One { final Net.Show s; int age; One(Net.Show s) { this.s = s; } int life() { return s.kind() == Net.Show.SPIKE ? SPIKE : (int) s.size(); } }
    private static final List<One> ALL = new ArrayList<>();

    public static void receive(Net.Show s) { if (ALL.size() < 400) ALL.add(new One(s)); }
    public static void tick() { ALL.removeIf(o -> ++o.age >= o.life()); }
    public static void clear() { ALL.clear(); }

    public static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (One o : ALL) {
            float t = o.age + partial;
            if (o.s.kind() == Net.Show.SPIKE) spike(pose, buffers, camera, o.s, t);
            else if (mc.level.getEntity(o.s.id()) instanceof Player p) {
                Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial);
                float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
                // out of the back, over a shoulder
                double side = Math.floorMod(o.s.a().hashCode(), 200) / 100.0 - 1;
                boolean own = p == mc.player && !camera.isDetached(); // past your eyes, not through them
                double off = own ? Math.copySign(0.45 + Math.abs(side) * 0.15, side) : side * 0.35;
                Vec3 from = feet.add(Vec3.directionFromRotation(0, yaw + 90).scale(off * p.getScale())).add(Vec3.directionFromRotation(0, yaw).scale(-0.2)).add(0, (own ? 0.95 : 1.25) * p.getScale(), 0);
                tendril(pose, buffers, camera, from, o.s.a(), side, o.s.color(), t, o.life());
            }
        }
    }

    private static void tendril(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 from, Vec3 to, double side, int color, float t, float life) {
        double reach = t < 4 ? t / 4 : t > life - 5 ? Math.max(0, (life - t) / 5) : 1;
        Vec3 way = to.subtract(from), dir = way.normalize(), r = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(dir);
        Vec3 last = from;
        int n = 18;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n * reach, bow = Math.sin(k * Math.PI);
            Vec3 now = from.add(way.scale(k)).add(u.scale(bow * (0.7 + 0.15 * Math.sin(t * 0.5 + side * 5)))).add(r.scale(bow * side * 0.9 + 0.06 * Math.sin(k * 14 - t * 0.9)));
            float w = (float) (0.09 * (1 - k * 0.6) * (1 + 0.25 * Math.sin(k * 20 - t)));
            Beams.ribbon(buffers, pose, camera, last, now.add(now.subtract(last).scale(0.35)), w * 1.35f, 0xFF000000 | color); // overlapping, or it looks cut up
            Beams.ribbon(buffers, pose, camera, last.add(u.scale(w * 0.3)), now.add(u.scale(w * 0.3)), w * 0.25f, 0xFF000000 | (color == 0x12161A || Math.max(color >> 16, Math.max(color >> 8 & 255, color & 255)) < 0x24 ? 0x3C6A66 : shade(color, Math.min(color >> 16 & 255, color & 255) > 0xA0 ? 0.75 : 1.7))); // wet
            last = now;
        }
    }

    /** a = where it comes out, b = which way it leans, size = how tall. */
    private static void spike(PoseStack pose, MultiBufferSource buffers, Camera camera, Net.Show s, float t) {
        float k = t < 4 ? t / 4 : t > SPIKE - 8 ? (SPIKE - t) / 8 : 1;
        k = Mth.clamp(k * (2 - k), 0, 1);
        double tall = s.size() * k, w = 0.13 + s.size() * 0.09;
        Vec3 d = s.b().normalize(), r = d.cross(Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(d), o = s.a().subtract(camera.getPosition()).subtract(d.scale(0.15));
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        double spin = s.a().x * 7;
        for (int i = 0; i < 6; i++) {
            double a = spin + i * Math.PI / 3, b = a + Math.PI / 3;
            Vec3 pa = r.scale(Math.cos(a) * w).add(u.scale(Math.sin(a) * w)), pb = r.scale(Math.cos(b) * w).add(u.scale(Math.sin(b) * w)), neck = d.scale(tall * 0.68), tip = d.scale(tall);
            int c = shade(s.color(), 0.62 + 0.38 * Math.abs(Math.sin(a * 1.3 + 0.6))), e = shade(s.color(), 0.85 + 0.3 * Math.abs(Math.cos(a)));
            quad(vc, pose, 0xF0000000 | c, o.add(pa), o.add(pb), o.add(pb).add(neck), o.add(pa).add(neck));
            quad(vc, pose, 0xF0000000 | e, o.add(pa).add(neck), o.add(pb).add(neck), o.add(tip), o.add(tip));
        }
    }

    private static int shade(int c, double k) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) out |= Math.min(255, (int) ((c >> s & 255) * k)) << s;
        return out;
    }

    private static void quad(VertexConsumer vc, PoseStack pose, int color, Vec3... v) { for (Vec3 p : v) vc.addVertex(pose.last().pose(), (float) p.x, (float) p.y, (float) p.z).setColor(color); }
}
