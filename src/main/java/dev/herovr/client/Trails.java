package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroConfig;
import dev.herovr.ability.HeroMeter;
import dev.herovr.gear.Loadout;
import dev.herovr.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Streaks of light behind heroes at speed, and a bang when they really get going. Worked out from how everyone moves, so nothing is sent. */
final class Trails {
    private Trails() {}

    private static final double FAST = 0.75, BOOM = 1.9;
    private static final int LONG = 16;

    private record Point(Vec3 at, Vec3 side, float bright) {}
    private static final class Trail { final Deque<Point> points = new ArrayDeque<>(); Vec3 last; int over, quiet; }

    private static final Map<Integer, Trail> ALL = new HashMap<>();

    static void tick(Minecraft mc) {
        ALL.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        for (Player p : mc.level.players()) {
            Trail t = ALL.computeIfAbsent(p.getId(), k -> new Trail());
            Vec3 now = p.position(), v = t.last == null ? Vec3.ZERO : now.subtract(t.last);
            t.last = now;
            if (t.quiet > 0) t.quiet--;
            double speed = v.length();
            boolean on = speed < 8 && !Loadout.of(p).isBare() && !p.isSpectator() && !p.isInvisible();
            if (speed >= 8) t.points.clear(); // that was a teleport
            float bright = on && HeroConfig.TRAILS.get() ? (float) Math.clamp((speed - FAST) / 0.6, 0, 1) : 0;
            if (bright > 0 || !t.points.isEmpty()) {
                Vec3 side = speed < 0.05 ? Vec3.ZERO : v.cross(new Vec3(0, 1, 0));
                t.points.addFirst(new Point(now.add(0, 1.05 * p.getScale(), 0), side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize(), bright));
                while (t.points.size() > LONG) t.points.removeLast();
                if (t.points.stream().noneMatch(x -> x.bright > 0)) t.points.clear();
            }
            t.over = on && speed > BOOM ? t.over + 1 : 0;
            if (t.over == 2 && t.quiet == 0 && HeroConfig.TRAILS.get()) {
                t.quiet = 80;
                Vec3 c = now.add(0, 1, 0), n = v.normalize();
                int color = HeroMeter.color(Loadout.of(p));
                for (int i = 0; i < 2; i++) Shows.ring(new Net.Show(Net.Show.RING, p.getId(), c.subtract(n.scale(i * 1.6)), n, i == 0 ? 0xFFFFFF : color, 4.5f - i * 1.5f));
                p.level().playLocalSound(c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2f, 0.6f, false);
                Shake.at(c, 0.5f);
                if (p == mc.player) for (var s : dev.herovr.gear.Side.values()) VRClient.rumble(s, 0.25f, 0.8f);
            }
        }
    }

    static void clear() { ALL.clear(); }

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (var e : ALL.entrySet()) {
            Trail t = e.getValue();
            if (t.points.size() < 2 || !(mc.level.getEntity(e.getKey()) instanceof Player p)) continue;
            int color = HeroMeter.color(Loadout.of(p));
            for (int k = -1; k <= 1; k++) {
                Point last = null;
                int i = 0;
                for (Point x : t.points) {
                    if (last != null && last.bright + x.bright > 0) {
                        float left = 1 - (i + partial) / LONG;
                        Vec3 a = at(last, k), b = at(x, k);
                        // not right through your own head
                        if (left > 0 && a.distanceToSqr(camera.getPosition()) > 1.4 && b.distanceToSqr(camera.getPosition()) > 1.4)
                            Beams.ribbon(buffers, pose, camera, a, b, (k == 0 ? 0.05f : 0.03f) * left, (int) (170 * left * (last.bright + x.bright) / 2) << 24 | (k == 0 ? 0xFFFFFF : color));
                    }
                    last = x;
                    i++;
                }
            }
        }
    }

    private static Vec3 at(Point p, int k) { return p.at.add(p.side.scale(k * 0.32)).add(0, k == 0 ? -0.25 : 0, 0); }
}
