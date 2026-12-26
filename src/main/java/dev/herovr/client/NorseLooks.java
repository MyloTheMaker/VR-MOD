package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.ability.NorseAbilities;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** The rainbow that comes down for you, and two ravens: on your shoulders, or off on an errand. */
final class NorseLooks {
    private NorseLooks() {}

    private static ModelResourceLocation model(String n) { return ModelResourceLocation.standalone(HeroVR.id("worn/" + n)); }
    private static final ModelResourceLocation BODY = model("raven_body"), LEFT = model("raven_wing_l"), RIGHT = model("raven_wing_r");
    static final List<ModelResourceLocation> MODELS = List.of(BODY, LEFT, RIGHT);

    private static final class Running { final Net.Show s; int age; Running(Net.Show s) { this.s = s; } }
    private static final List<Running> ALL = new ArrayList<>();

    static void receive(Net.Show s) {
        if (s.kind() == Net.Show.RAVEN) ALL.removeIf(r -> r.s.kind() == s.kind() && r.s.id() == s.id());
        ALL.add(new Running(s));
        if (s.kind() == Net.Show.BIFROST) Shake.at(s.a(), 0.6f);
    }

    static void tick() { ALL.removeIf(r -> ++r.age >= r.s.size()); }
    static void clear() { ALL.clear(); }

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : mc.level.players()) if (Loadout.of(p).gear(GearSlot.BACK).is(ModContent.RAVEN_MANTLE.get()) && Loadout.of(p).showsGear() && !p.isInvisible() && !p.isSpectator()) ravens(mc, pose, buffers, camera, p, partial);
    }

    /** After everything else, or what's behind the light wouldn't be drawn. */
    static void bridges(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        boolean first = true;
        for (Running r : ALL) if (r.s.kind() == Net.Show.BIFROST) {
            if (first) buffers.endBatch();
            first = false;
            bridge(pose, buffers, camera, r.s.a(), r.age + partial, r.s.size());
        }
    }

    /** Seven bands winding round each other, down out of the sky; it comes fast, and thins out when it's done. */
    private static void bridge(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 at, float t, float life) {
        double come = Mth.clamp(t / 4, 0, 1), left = Mth.clamp((life - t) / 10, 0, 1), high = 90, bottom = high * (1 - come * come);
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        Vec3 o = at.subtract(camera.getPosition());
        int n = NorseAbilities.RAINBOW.length, steps = 26;
        for (int i = 0; i < n; i++) for (int k = 0; k < steps; k++) {
            // short pieces near the ground, long ones far up
            double y0 = high * Math.pow(k / (double) steps, 2), y1 = high * Math.pow((k + 1) / (double) steps, 2);
            if (y1 <= bottom) continue;
            y0 = Math.max(y0, bottom);
            double r0 = (1.35 + y0 * 0.012) * (0.4 + 0.6 * left), r1 = (1.35 + y1 * 0.012) * (0.4 + 0.6 * left);
            double a = i * Math.PI * 2 / n + t * 0.09, w = Math.PI * 2 / n * 0.86, s0 = a + y0 * 0.05, s1 = a + y1 * 0.05;
            int c = NorseAbilities.RAINBOW[i], alpha = (int) (left * (115 + 35 * Math.sin(t * 0.7 + i * 1.7 + k)) * (1 - 0.75 * k / steps));
            int low = alpha << 24 | c, top = (int) (alpha * 0.92) << 24 | c;
            v(vc, m, o, s0, r0, y0, low);
            v(vc, m, o, s0 + w, r0, y0, low);
            v(vc, m, o, s1 + w, r1, y1, top);
            v(vc, m, o, s1, r1, y1, top);
        }
        for (int i = 0; i < 6; i++) { // sparks of light running down it
            double y = high * (1 - (t * 0.11 + i / 6.0) % 1), a = i * 2.4 + t * 0.3;
            if (y < bottom) continue;
            Vec3 q = at.add(Math.cos(a) * 0.7, y, Math.sin(a) * 0.7);
            Beams.ribbon(buffers, pose, camera, q, q.add(0, 5, 0), 0.03f, (int) (200 * left) << 24 | 0xFFFFFF);
        }
    }

    private static void v(VertexConsumer vc, Matrix4f m, Vec3 o, double a, double r, double y, int color) {
        vc.addVertex(m, (float) (o.x + Math.cos(a) * r), (float) (o.y + y), (float) (o.z + Math.sin(a) * r)).setColor(color);
    }

    private static void ravens(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, float partial) {
        Running errand = null;
        for (Running r : ALL) if (r.s.kind() == Net.Show.RAVEN && r.s.id() == p.getId()) errand = r;
        ItemStack stack = Loadout.of(p).gear(GearSlot.BACK);
        Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial);
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), time = p.tickCount + partial;
        double s = p.getScale();
        for (int i = 0; i < 2; i++) {
            Vec3 side = Vec3.directionFromRotation(0, yaw + 90).scale((i == 0 ? 0.36 : -0.36) * s);
            Vec3 home = feet.add(side).add(0, (p.isCrouching() ? 1.36 : 1.52) * s, 0);
            float face = yaw, flap = 0;
            Vec3 at = home;
            if (errand != null && (i == 0 || errand.s.b().x > 0)) {
                float t = errand.age + partial, life = errand.s.size();
                var who = errand.s.b().y >= 0 ? mc.level.getEntity((int) errand.s.b().y) : null;
                Vec3 goal = who != null ? who.getPosition(partial).add(0, who.getEyeHeight(), 0) : errand.s.a();
                double a = t * 0.28 + i * Math.PI, wide = who != null ? 0.9 : 2.2;
                Vec3 there = goal.add(Math.cos(a) * wide, 0.5 + Math.sin(t * 0.5 + i) * 0.35, Math.sin(a) * wide);
                double k = Mth.clamp(Math.min(t / 12, (life - t) / 14), 0, 1);
                k = k * k * (3 - 2 * k);
                at = home.lerp(there, k).add(0, Math.sin(k * Math.PI) * 1.2, 0);
                Vec3 way = k > 0.98 ? new Vec3(-Math.sin(a), 0, Math.cos(a)) : t < life / 2 ? there.subtract(home) : home.subtract(there);
                face = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
                flap = k > 0.02 ? 1 : 0;
            }
            // on a flat screen your own would only sit in front of your eyes
            if (flap == 0 && p == mc.player && !VRClient.active() && mc.options.getCameraType().isFirstPerson()) continue;
            float size = (float) (0.62 * s), beat = Mth.sin(time * 1.1f + i * 2);
            Vec3 o = at.subtract(camera.getPosition());
            int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(at.add(0, 0.3, 0)));
            pose.pushPose();
            pose.translate(o.x, o.y + (flap == 0 ? 0.03 : 0.16) * s, o.z);
            // now and then it looks about
            pose.mulPose(Axis.YP.rotationDegrees(180 - face + (flap == 0 ? 25 * Mth.sin((float) Math.floor(time / 37 + i * 0.5) * 2.1f) : 0)));
            if (flap == 0) pose.mulPose(Axis.XP.rotationDegrees(28)); // sits up
            pose.scale(size, size, size);
            GearRender.draw(stack, BODY, pose, buffers, light);
            for (int w = -1; w <= 1; w += 2) {
                pose.pushPose();
                pose.translate(w * 1 / 16f, 0, 0);
                if (flap > 0) pose.mulPose(Axis.ZP.rotationDegrees(w * 40 * beat));
                else { // folded back along its sides
                    pose.translate(w * 0.2f / 16, 0.6f / 16, -1 / 16f);
                    pose.mulPose(Axis.YP.rotationDegrees(w * -84));
                    pose.mulPose(Axis.XP.rotationDegrees(72));
                    pose.scale(0.86f, 1, 0.8f);
                }
                GearRender.draw(stack, w > 0 ? RIGHT : LEFT, pose, buffers, light);
                pose.popPose();
            }
            pose.popPose();
        }
    }
}
