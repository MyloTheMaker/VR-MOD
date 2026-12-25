package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.TechAbilities;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the tech gadgets put into the world: the drone, the hoverboard, a spinning drill, the whip and hologram decoys. */
final class TechLooks {
    private TechLooks() {}

    private static ModelResourceLocation model(String n) { return ModelResourceLocation.standalone(HeroVR.id("worn/" + n)); }
    private static final ModelResourceLocation DRONE = model("drone_body"), ROTOR = model("drone_rotor"), BOARD = model("hoverboard_deck"), BIT = model("drill_bit");
    static final List<ModelResourceLocation> MODELS = List.of(DRONE, ROTOR, BOARD, BIT);

    private static final class Running { final Net.Show s; int age; Running(Net.Show s) { this.s = s; } }
    private static final class Ride { float yaw, roll, out, last = -1; Vec3 drone; }

    private static final int WHIP = 10;
    private static final List<Running> ALL = new ArrayList<>();
    private static final Map<Integer, Ride> RIDES = new HashMap<>();
    private static boolean noDecoys;

    static void receive(Net.Show s) {
        ALL.removeIf(r -> r.s.kind() == s.kind() && r.s.id() == s.id() && s.kind() != Net.Show.WHIP);
        ALL.add(new Running(s));
    }

    static void tick() { ALL.removeIf(r -> ++r.age >= (r.s.kind() == Net.Show.WHIP ? WHIP : r.s.size())); }
    static void clear() { ALL.clear(); RIDES.clear(); }

    private static Running running(int kind, Player p) {
        for (Running r : ALL) if (r.s.kind() == kind && r.s.id() == p.getId()) return r;
        return null;
    }

    static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (RIDES.size() > 100) RIDES.clear();
        for (Player p : mc.level.players()) {
            Loadout l = Loadout.of(p);
            if (p.isInvisible() || p.isSpectator()) continue;
            Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial);
            boolean drone = l.isOn(Abilities.DRONE), board = l.isOn(Abilities.HOVERBOARD);
            if (!drone && !board) { RIDES.remove(p.getId()); continue; }
            float time = p.tickCount + partial;
            Ride r = RIDES.computeIfAbsent(p.getId(), k -> new Ride());
            float dt = r.last < 0 ? 0 : Mth.clamp(time - r.last, 0, 4);
            if (r.last < 0) r.yaw = p.getViewYRot(partial);
            r.last = time;
            r.out = Math.min(1, r.out + dt * 0.12f);
            if (board) board(pose, buffers, camera, p, l.gear(GearSlot.BACK), feet, r, dt, time, partial);
            else if (drone) drone(pose, buffers, camera, p, l.gear(GearSlot.BACK), feet, r, dt, time, partial);
        }
        for (Running r : ALL) {
            if (!(mc.level.getEntity(r.s.id()) instanceof Player p)) continue;
            if (r.s.kind() == Net.Show.WHIP) whip(pose, buffers, camera, HeldLooks.aim(mc, p, Side.values()[(int) r.s.size() & 1], partial).pos(), r.s, r.age + partial);
            else if (r.s.kind() == Net.Show.DECOY) decoy(mc, pose, buffers, camera, p, r.s, r.age + partial, partial);
        }
    }

    private static int light(Player p, Vec3 at) { return LevelRenderer.getLightColor(p.level(), BlockPos.containing(at)); }

    private static void drone(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, ItemStack stack, Vec3 feet, Ride r, float dt, float time, float partial) {
        if (stack.isEmpty()) return;
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        Vec3 home = TechAbilities.drone(feet, yaw, time);
        if (r.drone == null || r.drone.distanceTo(home) > 8) r.drone = feet.add(0, 1.2, 0); // comes out of the pack
        r.drone = r.drone.lerp(home, 1 - Math.exp(-dt * 0.35));
        Vec3 at = r.drone;
        float pitch = (float) Mth.clamp(home.distanceTo(r.drone) * 25, 0, 30);
        Running strike = running(Net.Show.DRONE, p);
        if (strike != null) {
            float t = strike.age + partial, k = t < 8 ? t / 8 : 1 - (t - 8) / (strike.s.size() - 8);
            at = at.lerp(strike.s.a(), Mth.clamp(k * k * (3 - 2 * k), 0, 1));
            pitch = t < 8 ? 40 : -20;
            Vec3 way = strike.s.a().subtract(r.drone);
            yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        }
        Vec3 o = at.subtract(camera.getPosition());
        int light = light(p, at);
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-pitch + 3 * Mth.sin(time * 0.13f)));
        pose.mulPose(Axis.ZP.rotationDegrees(4 * Mth.sin(time * 0.09f)));
        GearRender.draw(stack, DRONE, pose, buffers, light);
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate((i & 1) == 0 ? -5 / 16f : 5 / 16f, 1.6f / 16, (i & 2) == 0 ? -5 / 16f : 5 / 16f);
            pose.mulPose(Axis.YP.rotationDegrees((time * 97 + i * 40) % 360 * ((i == 0 || i == 3) ? 1 : -1)));
            GearRender.draw(stack, ROTOR, pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void board(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, ItemStack stack, Vec3 feet, Ride r, float dt, float time, float partial) {
        if (stack.isEmpty()) return;
        double vx = p.getX() - p.xo, vz = p.getZ() - p.zo, speed = Math.hypot(vx, vz);
        float want = speed > 0.08 ? (float) Math.toDegrees(Math.atan2(-vx, vz)) : p.getViewYRot(partial), turn = Mth.wrapDegrees(want - r.yaw);
        if (speed > 0.08 && Math.abs(turn) > 110) turn = Mth.wrapDegrees(turn + 180); // riding backwards is fine too
        float ease = 1 - (float) Math.exp(-dt * 0.3f);
        r.yaw += turn * ease;
        r.roll += (Mth.clamp(turn * 1.2f, -28, 28) - r.roll) * ease;
        Running flip = running(Net.Show.FLIP, p);
        float spin = flip == null ? 0 : 360 * Mth.clamp((flip.age + partial) / flip.s.size(), 0, 1);
        double drop = flip == null ? 0 : 0.35 * Math.sin(Math.PI * Mth.clamp((flip.age + partial) / flip.s.size(), 0, 1));
        Vec3 at = feet.add(0, -0.02 - drop, 0), o = at.subtract(camera.getPosition());
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - r.yaw));
        pose.mulPose(Axis.XP.rotationDegrees((float) Mth.clamp((p.getY() - p.yo) * 45, -25, 30)));
        pose.mulPose(Axis.ZP.rotationDegrees(-r.roll + spin));
        float s = Math.min(1, r.out * 1.4f);
        pose.scale(s, s, s);
        GearRender.draw(stack, BOARD, pose, buffers, light(p, at.add(0, 0.3, 0)));
        pose.popPose();
        // light under it
        int color = GearItem.glow(Loadout.of(p), GearSlot.BACK, 0x4AF0E0);
        Vec3 f = Vec3.directionFromRotation(0, r.yaw), back = at.subtract(f.scale(0.55));
        for (int i = 0; i < 4; i++) {
            float k = (time * 0.12f + i / 4f) % 1;
            Vec3 c = at.add(0, -0.1 - k * 0.35, 0);
            double w = 0.16 * (1 - k * 0.5), len = 0.42 * (1 - k * 0.4);
            for (int e = -1; e <= 1; e += 2) Beams.ribbon(buffers, pose, camera, c.add(f.scale(len)).add(f.z * w * e, 0, -f.x * w * e), c.subtract(f.scale(len)).add(f.z * w * e, 0, -f.x * w * e), 0.012f, (int) (150 * (1 - k)) << 24 | color);
        }
        if (speed > 0.25) for (int e = -1; e <= 1; e += 2) {
            Vec3 b = back.add(f.z * 0.12 * e, 0, -f.x * 0.12 * e);
            Beams.ribbon(buffers, pose, camera, b, b.subtract(f.scale(Math.min(1.6, speed * 1.5))), 0.03f, 0x90000000 | color);
        }
    }

    static void drill(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Side side, Aim aim, float age) {
        ItemStack stack = Loadout.of(p).gear(GearSlot.wrist(side));
        if (!stack.is(ModContent.DRILL_GAUNTLET.get())) return;
        Vec3 d = aim.dir(), at = aim.pos().add(d.scale((dev.herovr.vr.VR.isVR(p) || p == Minecraft.getInstance().player && VRClient.active() ? 0.32 : 0.62) * p.getScale())), o = at.subtract(camera.getPosition());
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z));
        pose.mulPose(Axis.YP.rotationDegrees(age * 61 % 360));
        float s = 0.9f * p.getScale() * Mth.clamp(age / 3, 0.2f, 1);
        pose.scale(s, s, s);
        GearRender.draw(stack, BIT, pose, buffers, light(p, aim.pos()));
        pose.popPose();
    }

    /** Snakes out, straightens with a crack, and comes back. */
    private static void whip(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 from, Net.Show s, float t) {
        double reach = t < 3 ? t / 3 : t < 6 ? 1 : 1 - (t - 6) / (WHIP - 6), wild = t < 4 ? 1 - t / 4 : t > 6 ? (t - 6) / 5 : 0;
        Vec3 way = s.a().subtract(from), to = from.add(way.scale(Math.max(0.05, reach)));
        if (way.lengthSqr() < 0.01) return;
        Vec3 dir = way.normalize(), r = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(dir);
        int n = 26;
        Vec3 last = from;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n, a = k * 11 - t * 1.7, amp = Math.min(1, k * 3) * (0.75 * wild + 0.03);
            Vec3 now = from.lerp(to, k).add(u.scale(Math.sin(a) * amp)).add(r.scale(Math.cos(a * 0.8) * amp * 0.6));
            float w = (float) (0.042 * (1 - k * 0.65) * Math.min(1, 0.25 + k * 3)); // thin right at your eyes
            Beams.ribbon(buffers, pose, camera, last, now, w * 2.6f, 0x50000000 | s.color());
            Beams.ribbon(buffers, pose, camera, last, now, w, 0xF0000000 | s.color());
            Beams.ribbon(buffers, pose, camera, last, now, w * 0.4f, 0xF0FFFFFF);
            last = now;
        }
        if (t > 2.5f && t < 5) for (int i = 0; i < 8; i++) { // the crack
            Vec3 o = r.scale(Math.cos(i * Math.PI / 4)).add(u.scale(Math.sin(i * Math.PI / 4)));
            Beams.ribbon(buffers, pose, camera, to.add(o.scale(0.15 * (t - 2.5))), to.add(o.scale(0.35 * (t - 2))), 0.02f, 0xE0FFFFFF);
        }
    }

    /** You again, over there, with lines running through and a light under it. */
    private static void decoy(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Net.Show s, float t, float partial) {
        float left = s.size() - t;
        double h = p.getBbHeight(), grow = Math.min(1, t / 6);
        boolean gap = (left < 30 || t < 8) && ((int) (t * 1.3f)) % 3 == 0 || ((int) t) % 47 == 0; // flickers
        if (!gap && !noDecoys) {
            Vec3 o = s.a().subtract(camera.getPosition());
            try {
                mc.getEntityRenderDispatcher().render(p, o.x, o.y, o.z, p.getViewYRot(partial), partial, pose, buffers, LightTexture.FULL_BRIGHT);
            } catch (Throwable e) {
                HeroVR.LOG.error("Can't draw decoys", e);
                noDecoys = true;
            }
        }
        for (int i = 0; i < 14; i++) hoop(pose, buffers, camera, s.a().add(0, (i / 14.0 + t * 0.008) % 1 * h * grow, 0), 0.47, 0.008f, 0x70000000 | s.color());
        hoop(pose, buffers, camera, s.a().add(0, (t * 0.05) % 1 * h, 0), 0.52, 0.02f, 0xD0FFFFFF);
        for (int i = 0; i < 3; i++) hoop(pose, buffers, camera, s.a().add(0, 0.03, 0), 0.3 + i * 0.16, 0.02f, 0xC0000000 | s.color());
    }

    private static void hoop(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 c, double r, float w, int color) {
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI / 7, b = (i + 1) * Math.PI / 7;
            Beams.ribbon(buffers, pose, camera, c.add(Math.cos(a) * r, 0, Math.sin(a) * r), c.add(Math.cos(b) * r, 0, Math.sin(b) * r), w, color);
        }
    }
}
