package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Draws webs and beams in the world. */
public final class Beams {
    private Beams() {}

    private static final int WEB = 0xF5F5FA;

    private static final class Flash {
        final Vec3 from, to; final int color; final float width; final int life; int age;
        Flash(Vec3 from, Vec3 to, int color, float width, int life) { this.from = from; this.to = to; this.color = color; this.width = width; this.life = life; }
    }

    private static final List<Flash> FLASHES = new ArrayList<>();

    public static void add(Vec3 from, Vec3 to, int color, float width, int life) { FLASHES.add(new Flash(from, to, color, width, Math.max(1, life))); }

    private static boolean dark(int c) { return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255) < 90; }

    static void tick() { FLASHES.removeIf(f -> ++f.age >= f.life); }
    static void clear() { FLASHES.clear(); }

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (FLASHES.isEmpty() && !Swing.swinging() && Swing.OTHERS.isEmpty()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        Vec3 cam = camera.getPosition();
        for (Player p : mc.level.players()) for (Side side : Side.values()) {
            List<Vec3> pts = BodyMotion.line(p, side);
            if (pts == null) continue;
            int web = 0xF0000000 | GearItem.glow(Loadout.of(p), GearSlot.wrist(side), WEB);
            float age = p == mc.player ? Swing.LINES[side.ordinal()].age + partial : 20;
            Vec3 from = wrist(mc, p, side, camera, partial);
            Side helper = p == mc.player ? Swing.LINES[side.ordinal()].helper : null;
            Aim grab = helper == null ? null : VRClient.renderHand(helper);
            if (grab != null) { strand(vc, m, cam, from, grab.pos(), 99, web); from = grab.pos(); } // through your other hand
            strand(vc, m, cam, from, pts.get(pts.size() - 1), age, web);
            for (int i = pts.size() - 1; i > 0; i--) strand(vc, m, cam, pts.get(i), pts.get(i - 1), 99, web);
        }
        for (Flash f : FLASHES) {
            float left = 1 - (f.age + partial) / f.life;
            if (left <= 0) continue;
            int a = (int) ((f.color >>> 24) * left);
            ribbon(vc, m, cam, f.from, f.to, f.width * (0.5f + 0.5f * left), (a << 24) | (f.color & 0xFFFFFF));
            ribbon(vc, m, cam, f.from, f.to, f.width * 0.4f * left, (a << 24) | (dark(f.color) ? 0 : 0xFFFFFF)); // darkness has no bright middle
        }
    }

    /** Where the web leaves the wrist. */
    private static Vec3 wrist(Minecraft mc, Player p, Side side, Camera camera, float partial) {
        if (p == mc.player) {
            Aim a = VRClient.renderHand(side);
            if (a != null) return a.pos();
            if (mc.options.getCameraType().isFirstPerson()) {
                // the camera's own directions, which are still right upside down
                Vec3 f = new Vec3(camera.getLookVector()), u = new Vec3(camera.getUpVector()), r = f.cross(u);
                // from the wrist of the arm you see, which goes up in the first ticks (client/anim, WEB_SWING)
                double up = Mth.clamp((Swing.LINES[side.ordinal()].age + partial - 2) / 5.0, 0, 1);
                return camera.getPosition().add(f.scale(0.62)).add(r.scale(side == Side.RIGHT ? 0.32 : -0.32)).add(u.scale(-0.2 + 0.36 * up));
            }
        } else {
            Aim a = VR.hand(p, side);
            if (a != null) return a.pos();
        }
        // on the model: the arm is straight up along the tilted body
        double yaw = Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
        double s = (side == Side.RIGHT ? -0.36 : 0.36) * p.getScale();
        var q = BodyMotion.tilt(p, partial);
        var off = new org.joml.Vector3f((float) (Math.cos(yaw) * s), (float) (0.95 * p.getScale()), (float) (Math.sin(yaw) * s));
        if (q != null) q.transform(off);
        return p.getPosition(partial).add(off.x, off.y + p.getScale(), off.z);
    }

    /** A web line: shoots out over 3 ticks, slack until it catches. */
    private static void strand(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float age, int color) {
        float out = Mth.clamp(age / 3f, 0, 1);
        Vec3 end = a.lerp(b, out), prev = a;
        int n = 14;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            t = t * t * 0.5 + t * 0.5; // shorter pieces near the hand
            Vec3 cur = a.lerp(end, t).add(0, -Math.sin(t * Math.PI) * (1 - out) * 0.6, 0);
            // thinner right in front of your eyes
            ribbon(vc, m, cam, prev, cur, (float) Mth.clamp(cur.distanceTo(cam) * 0.008, 0.006, 0.03), color);
            prev = cur;
        }
    }

    public static void ribbon(MultiBufferSource buffers, PoseStack pose, Camera camera, Vec3 a, Vec3 b, float width, int color) {
        ribbon(buffers.getBuffer(RenderType.debugQuads()), pose.last().pose(), camera.getPosition(), a, b, width, color);
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float width, int color) {
        Vec3 side = b.subtract(a).cross(a.subtract(cam));
        if (side.lengthSqr() < 1e-9) return;
        side = side.normalize().scale(width);
        for (Vec3 v : new Vec3[]{a.add(side), a.subtract(side), b.subtract(side), b.add(side)})
            vc.addVertex(m, (float) (v.x - cam.x), (float) (v.y - cam.y), (float) (v.z - cam.z)).setColor(color);
    }
}
