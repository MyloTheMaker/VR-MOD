package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.ability.RiptideAbilities;
import dev.herovr.client.anim.Anims;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Things that are there as long as a button is held, drawn fresh every frame so they stick to the hand: barrier, blade, water jet and ice beam. */
public final class HeldLooks {
    private HeldLooks() {}

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : mc.level.players()) for (Side side : Side.values()) {
            Ability a = Anims.held(p, side);
            if (a != Abilities.BARRIER && a != Abilities.WATER_JET && a != Abilities.ICE_BEAM && a != Abilities.PHOTON_BLADE && a != Abilities.LASER_EYES && a != Abilities.SPIRIT_WAVE && a != Abilities.DRILL) continue;
            float age = Anims.heldFor(p, side) + partial;
            Aim aim = aim(mc, p, side, partial);
            int color = GearItem.glow(Loadout.of(p), GearSlot.wrist(side), 0x8CF0F0);
            if (a == Abilities.DRILL) TechLooks.drill(pose, buffers, camera, p, side, aim, age);
            else if (a == Abilities.LASER_EYES) lasers(pose, buffers, camera, mc, p, age, partial);
            else if (a == Abilities.SPIRIT_WAVE) {
                float k = Mth.clamp(age / dev.herovr.ability.HeroAbilities.CHARGE, 0, 1), r = (0.05f + 0.24f * k) * (1 + 0.08f * Mth.sin(age * 1.9f));
                Vec3 c = aim.pos().add(aim.dir().scale(0.25 + r));
                Shows.sphere(pose, buffers, camera, c, r * 0.6, 0xFFFFFF, 210, age * 6, false);
                Shows.sphere(pose, buffers, camera, c, r, color, 110, age * 9, false);
                for (int i = 0; i < 5; i++) { double t = age * 0.5 + i * 1.256; Vec3 o = new Vec3(Math.cos(t), Math.sin(t * 1.7), Math.sin(t)).scale(r * 1.5); Beams.ribbon(buffers, pose, camera, c.add(o), c.add(o.scale(0.6)), 0.012f, 0xC0000000 | color); }
            } else if (a == Abilities.BARRIER) barrier(pose, buffers, camera, aim, color, age);
            else if (a == Abilities.PHOTON_BLADE) blade(pose, buffers, camera, p, aim, side, color, age, partial);
            else jet(pose, buffers, camera, p, aim, color, age, a == Abilities.ICE_BEAM ? dev.herovr.ability.FrostAbilities.REACH * dev.herovr.gear.Upgrades.range(p, a, side) : RiptideAbilities.reach(p));
        }
    }

    public static Aim aim(Minecraft mc, Player p, Side side, float partial) {
        Aim a = p == mc.player ? VRClient.renderHand(side) : null;
        if (a == null) a = VR.hand(p, side);
        if (a != null) return a;
        Vec3 look = p.getViewVector(partial), right = Vec3.directionFromRotation(0, p.getViewYRot(partial) + 90);
        double s = p.getScale();
        return new Aim(p.getEyePosition(partial).add(right.scale(side == Side.RIGHT ? 0.3 * s : -0.3 * s)).add(0, -0.25 * s, 0).add(look.scale(0.4 * s)), look);
    }

    private static void lasers(PoseStack pose, MultiBufferSource buffers, Camera camera, Minecraft mc, Player p, float age, float partial) {
        Aim head = p == mc.player ? VRClient.head() : null;
        Vec3 look = head != null ? head.dir() : p.getViewVector(partial), eye = head != null ? head.pos() : p == mc.player && mc.options.getCameraType().isFirstPerson() ? camera.getPosition() : p.getEyePosition(partial);
        double s = p.getScale(), reach = dev.herovr.ability.HeroAbilities.LASER * dev.herovr.gear.Upgrades.range(p, Abilities.LASER_EYES, Side.RIGHT) * Mth.clamp(age / 3, 0, 1);
        Vec3 to = p.level().clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        Vec3 r = look.cross(Math.abs(look.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(look);
        int color = GearItem.glow(Loadout.of(p), GearSlot.HEAD, 0xFF3A30);
        // from just under your own eyes, or it would only be a dot
        boolean own = p == mc.player && (head != null || mc.options.getCameraType().isFirstPerson());
        for (int i = -1; i <= 1; i += 2) {
            Vec3 from = eye.add(r.scale(i * (own ? 0.16 : 0.09) * s)).add(u.scale((own ? -0.12 : 0) * s)).add(look.scale((own ? 0.45 : 0.24) * s));
            double all = from.distanceTo(to);
            Vec3 last = from;
            for (double t = 0.04; ; t = Math.min(1, t * 1.7)) { // thin near the eyes, in pieces that get longer
                Vec3 now = from.lerp(to, t);
                float w = (float) Mth.clamp(0.006 + t * all * 0.006, 0.006, 0.032) * (1 + 0.2f * Mth.sin(age * 2.7f));
                Beams.ribbon(buffers, pose, camera, last, now, w * 2.2f, 0x48000000 | color);
                Beams.ribbon(buffers, pose, camera, last, now, w, 0xD0000000 | color);
                Beams.ribbon(buffers, pose, camera, last, now, w * 0.4f, 0xF0FFFFFF);
                last = now;
                if (t >= 1) break;
            }
        }
    }

    /** Seven hexagons, popping up from the middle. */
    private static void barrier(PoseStack pose, MultiBufferSource buffers, Camera camera, Aim aim, int color, float age) {
        Vec3 f = aim.dir(), r = f.cross(Math.abs(f.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(f);
        Vec3 c = aim.pos().add(f.scale(1.6)), cam = camera.getPosition();
        double cell = 0.52;
        for (int i = 0; i < 7; i++) {
            float grow = Mth.clamp((age - (i == 0 ? 0 : 1.5f + i * 0.3f)) / 3, 0, 1);
            if (grow <= 0) continue;
            double t = Math.toRadians(60 * i + 30), d = i == 0 ? 0 : cell * Math.sqrt(3);
            Vec3 mid = c.add(r.scale(Math.cos(t) * d)).add(u.scale(Math.sin(t) * d)).subtract(f.scale(i == 0 ? 0 : 0.18)); // slightly domed
            float pulse = 0.5f + 0.5f * Mth.sin(age * 0.25f - i);
            int line = ((int) (120 + 60 * pulse) << 24) | color, fill = ((int) (24 + 16 * pulse) << 24) | color;
            Vec3[] v = new Vec3[6];
            for (int k = 0; k < 6; k++) {
                double a = Math.toRadians(60 * k), s = cell * 0.94 * grow;
                v[k] = mid.add(r.scale(Math.cos(a) * s)).add(u.scale(Math.sin(a) * s));
            }
            VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
            Matrix4f m = pose.last().pose();
            quad(vc, m, cam, fill, v[0], v[1], v[2], v[3]);
            quad(vc, m, cam, fill, v[0], v[3], v[4], v[5]);
            for (int k = 0; k < 6; k++) Beams.ribbon(buffers, pose, camera, v[k], v[(k + 1) % 6], 0.012f, line);
        }
    }

    /** A blade of light. In a real hand it points where the hand points; on a flat screen it slashes from side to side. */
    private static void blade(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Aim aim, Side side, int color, float age, float partial) {
        float grow = Mth.clamp(age / 3, 0, 1);
        Vec3 from = aim.pos(), dir = aim.dir();
        if (!VR.isVR(p) && !(p == Minecraft.getInstance().player && VRClient.active())) {
            Vec3 f = p.getViewVector(partial), r = Vec3.directionFromRotation(0, p.getViewYRot(partial) + 90), u = r.cross(f);
            // the same back and forth as the arm in client/anim/Anims: -1 = out to its own side, 1 = across the body
            double s = p.getScale(), out = side == Side.RIGHT ? 1 : -1, a = -Math.cos((age - 2) * Math.PI * 2 / 9);
            boolean own = p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            from = p.getEyePosition(partial).add(r.scale(out * (own ? 0.16 - 0.22 * a : 0.23 - 0.42 * a) * s)).add(u.scale((own ? -0.18 + 0.08 * a : -0.28) * s)).add(f.scale((own ? 0.75 : 0.6) * s));
            dir = f.scale(0.75).add(u.scale(0.55 - 0.25 * Math.abs(a))).add(r.scale(-out * a * 0.95)).normalize();
        }
        Vec3 to = from.add(dir.scale(dev.herovr.ability.PhotonAbilities.BLADE * grow * p.getScale()));
        float hum = 1 + 0.12f * Mth.sin(age * 2.3f);
        Beams.ribbon(buffers, pose, camera, from, to, 0.075f * hum, 0x50000000 | color);
        Beams.ribbon(buffers, pose, camera, from, to, 0.042f * hum, 0xA0000000 | color);
        Beams.ribbon(buffers, pose, camera, from, to, 0.02f, 0xF8FFFFFF);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 cam, int color, Vec3... v) {
        for (Vec3 p : v) vc.addVertex(m, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(color);
    }

    /** Three strands twisting round each other, getting wider. */
    private static void jet(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Aim aim, int color, float age, double far) {
        double reach = far * Mth.clamp(age / 4, 0, 1);
        Vec3 from = aim.pos(), f = aim.dir();
        reach = p.level().clip(new ClipContext(from, from.add(f.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().distanceTo(from);
        Vec3 r = f.cross(Math.abs(f.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(f);
        for (int s = 0; s < 4; s++) {
            Vec3 last = null;
            for (double d = 0; d <= reach + 0.01; d += Math.max(0.2, reach / 24)) {
                double a = d * 1.6 - age * 0.9 + s * Math.PI * 2 / 3, w = s == 3 ? 0 : 0.03 + d * 0.012;
                Vec3 now = from.add(f.scale(d)).add(r.scale(Math.cos(a) * w)).add(u.scale(Math.sin(a) * w));
                // thin near your eyes
                float wide = (float) ((s == 3 ? 0.02 : 0.012) + d * 0.004);
                if (last != null) Beams.ribbon(buffers, pose, camera, last, now, wide, s == 3 ? 0xB0FFFFFF : 0x90000000 | color);
                last = now;
            }
        }
    }
}
