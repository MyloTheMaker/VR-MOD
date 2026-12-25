package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.ability.Abilities;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/**
 * Helper arms, drawn in the world rather than on the player model, so you see your own reaching past you. Each is a
 * curve from your back to where its claw is: swaying, striking, or feeling for the wall you're climbing.
 */
final class ArmLooks {
    private ArmLooks() {}

    private static final int PARTS = 9, STRIKE = 9;

    private static final class Arms {
        final Vec3[] at = new Vec3[4]; // what an arm is striking
        final float[] since = {99, 99, 99, 99};
        float out, last = -1;
    }

    private static final Map<Integer, Arms> ALL = new HashMap<>();

    static void strike(int player, int arm, Vec3 at) {
        var level = Minecraft.getInstance().level;
        if (level == null || level.getEntity(player) == null || arm < 0 || arm > 3) return;
        Arms a = ALL.computeIfAbsent(player, k -> new Arms());
        a.at[arm] = at;
        a.since[arm] = 0;
    }

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (ALL.size() > 100) ALL.clear();
        for (Player p : mc.level.players()) {
            Loadout l = Loadout.of(p);
            ItemStack stack = l.gear(GearSlot.BACK);
            boolean on = l.isOn(Abilities.HELPER_ARMS) && l.showsGear() && !p.isInvisible() && !p.isSpectator();
            Arms a = ALL.get(p.getId());
            if (a == null) { if (!on) continue; ALL.put(p.getId(), a = new Arms()); }
            float time = p.tickCount + partial, dt = a.last < 0 ? 0 : Mth.clamp(time - a.last, 0, 4);
            a.last = time;
            a.out += Mth.clamp((on ? 1 : 0) - a.out, -0.14f * dt, 0.09f * dt);
            for (int i = 0; i < 4; i++) a.since[i] += dt;
            if (a.out <= 0.01f || stack.isEmpty()) continue;
            draw(pose, buffers, camera, mc, p, a, stack, time, partial);
        }
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, Camera camera, Minecraft mc, Player p, Arms a, ItemStack stack, float time, float partial) {
        double s = p.getScale();
        Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial), cam = camera.getPosition();
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        Vec3 f = Vec3.directionFromRotation(0, yaw), r = Vec3.directionFromRotation(0, yaw + 90);
        double low = p.isCrouching() ? -0.25 : 0;
        boolean climbing = p.horizontalCollision && !p.onGround();
        int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(p.getEyePosition(partial)));
        for (int i = 0; i < 4; i++) {
            double side = i % 2 == 0 ? 1 : -1, high = i < 2 ? 1 : 0, sway = Math.sin(time * 0.09 + i * 1.7), nod = Math.cos(time * 0.07 + i * 2.3);
            Vec3 root = feet.add(f.scale(-0.27 * s)).add(r.scale(side * 0.13 * s)).add(0, (1.02 + 0.22 * high + low) * s, 0);
            Vec3 claw = root.add(r.scale(side * (0.75 + 0.15 * high + 0.08 * sway) * s)).add(f.scale((0.5 - 0.15 * high + 0.1 * nod) * s)).add(0, (high > 0 ? 0.85 + 0.08 * sway : -0.35 + 0.08 * nod) * s, 0);
            if (high > 0 && p == mc.player && (VRClient.active() || mc.options.getCameraType().isFirstPerson())) claw = claw.add(r.scale(side * 0.25 * s)).add(f.scale(-0.3 * s));
            if (climbing) { // two hold while two move
                double step = (feet.y * 0.9 + (i == 0 || i == 3 ? 0 : 0.5)) % 1;
                claw = root.add(f.scale(0.62 * s)).add(r.scale(side * 0.8 * s)).add(0, ((high > 0 ? 0.95 : 0.1) + 0.45 - step * 0.9) * s, 0);
            }
            float t = a.since[i];
            if (t < STRIKE && a.at[i] != null) claw = claw.lerp(a.at[i], Mth.sin(t / STRIKE * Mth.PI)); // there and back
            claw = root.lerp(claw, a.out);
            // bends up and backwards on the way
            Vec3 bend = root.lerp(claw, 0.4).add(f.scale(-0.45 * s * a.out)).add(r.scale(side * 0.3 * s * a.out)).add(0, (high > 0 ? 0.35 : -0.05) * s * a.out, 0);
            Vec3 last = root;
            for (int k = 1; k <= PARTS; k++) {
                double q = k / (double) PARTS;
                Vec3 now = root.scale((1 - q) * (1 - q)).add(bend.scale(2 * q * (1 - q))).add(claw.scale(q * q));
                part(pose, buffers, stack, last, now, cam, light, k == PARTS, s);
                last = now;
            }
        }
    }

    private static void part(PoseStack pose, MultiBufferSource buffers, ItemStack stack, Vec3 from, Vec3 to, Vec3 cam, int light, boolean end, double s) {
        Vec3 d = to.subtract(from), mid = end ? from : from.add(to).scale(0.5);
        double length = d.length();
        if (length < 1e-3) return;
        pose.pushPose();
        pose.translate(mid.x - cam.x, mid.y - cam.y, mid.z - cam.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) (d.x / length), (float) (d.y / length), (float) (d.z / length)));
        if (end) pose.scale((float) s, (float) s, (float) s); else pose.scale((float) s, (float) (length * 16 / 4 * 1.06), (float) s); // the part is 4 long
        GearRender.draw(stack, end ? GearRender.CLAW : GearRender.ARM, pose, buffers, light);
        pose.popPose();
    }
}
