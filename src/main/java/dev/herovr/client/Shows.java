package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.HeroAbilities;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Short things the server tells everyone to draw: a stretched arm, a flying fist of light, shockwave rings, clones. And the light dome. */
final class Shows {
    private Shows() {}

    static final ModelResourceLocation RUBBER = model("elastic_arm_part"), RUBBER_FIST = model("elastic_fist"), LIGHT_FIST = model("light_fist");
    private static ModelResourceLocation model(String n) { return ModelResourceLocation.standalone(HeroVR.id("worn/" + n)); }

    private static final class Running { final Net.Show s; final int life; int age; Running(Net.Show s, int life) { this.s = s; this.life = life; } }
    private record Clones(int n, int until) {}

    private static final List<Running> ALL = new ArrayList<>();
    private static final Map<Integer, Clones> CLONES = new HashMap<>();
    private static final Map<Integer, Integer> DOMES = new HashMap<>();
    private static boolean noClones;

    static void receive(Net.Show s) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        switch (s.kind()) {
            case Net.Show.WORD -> Comic.add(s.a(), s.color(), s.size());
            case Net.Show.CLONES -> {
                var e = mc.level.getEntity(s.id());
                if (s.size() < 1 || e == null) CLONES.remove(s.id()); else CLONES.put(s.id(), new Clones((int) s.size(), e.tickCount + (int) s.a().x));
            }
            case Net.Show.RING -> { ring(s); Shake.at(s.a(), s.size() * 0.12f); }
            case Net.Show.STRETCH -> ALL.add(new Running(s, 9));
            case Net.Show.FIST -> ALL.add(new Running(s, (int) Math.ceil(s.b().length() / HeroAbilities.FIST_SPEED) + 1));
            case Net.Show.WHIP, Net.Show.DRONE, Net.Show.FLIP, Net.Show.DECOY -> TechLooks.receive(s);
            case Net.Show.BIFROST, Net.Show.RAVEN -> NorseLooks.receive(s);
            case Net.Show.HANDS -> GraveHands.receive(s);
            case Net.Show.TENDRIL, Net.Show.SPIKE -> dev.herovr.client.mech.SuitShows.receive(s);
            default -> {}
        }
    }

    /** size = how wide it gets, b = which way it faces. */
    static void ring(Net.Show s) { ALL.add(new Running(s, 9 + (int) s.size())); }

    static void tick() { NorseLooks.tick(); GraveHands.tick(); ALL.removeIf(r -> ++r.age >= r.life); }
    static void clear() { NorseLooks.clear(); GraveHands.clear(); ALL.clear(); CLONES.clear(); DOMES.clear(); }

    static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        NorseLooks.render(pose, buffers, camera, partial);
        GraveHands.render(pose, buffers, camera, partial);
        LightLooks.render(pose, buffers, camera, partial);
        for (Running r : ALL) {
            float t = r.age + partial, k = Math.min(1, t / r.life);
            if (r.s.kind() == Net.Show.RING) ringLook(pose, buffers, camera, r.s.a(), r.s.b(), r.s.color(), r.s.size() * (1 - (1 - k) * (1 - k)), 1 - k);
            else if (mc.level.getEntity(r.s.id()) instanceof Player p) {
                Side side = Side.values()[(int) r.s.size() & 1];
                ItemStack stack = Loadout.of(p).gear(GearSlot.wrist(side));
                if (stack.isEmpty()) continue;
                if (r.s.kind() == Net.Show.STRETCH) stretch(pose, buffers, camera, HeldLooks.aim(mc, p, side, partial).pos(), r.s.a(), stack, k, p);
                else {
                    Vec3 dir = r.s.b().normalize(), at = r.s.a().add(dir.scale(Math.min(r.s.b().length(), t * HeroAbilities.FIST_SPEED)));
                    float grow = Math.min(1, t / 2.5f);
                    fist(pose, buffers, stack, at.subtract(camera.getPosition()), dir, 3.2f * grow);
                    for (int i = 0; i < 6; i++) { // rushing past it
                        Vec3 o = around(dir, i * Math.PI / 3 + t * 0.2, 0.75);
                        Beams.ribbon(buffers, pose, camera, at.add(o), at.add(o).subtract(dir.scale(1.6 * grow)), 0.03f, 0x90000000 | r.s.color());
                    }
                }
            }
        }
        for (Player p : mc.level.players()) dome(pose, buffers, camera, p, partial);
        clones(mc, pose, buffers, camera, partial);
        NorseLooks.bridges(pose, buffers, camera, partial);
    }

    /** Raised, with the fingers towards whoever sent it: from straight behind, a fist is only a box. */
    private static void fist(PoseStack pose, MultiBufferSource buffers, ItemStack stack, Vec3 at, Vec3 dir, float size) {
        float up = (float) Math.asin(Mth.clamp(dir.y, -1, 1));
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(com.mojang.math.Axis.YP.rotation((float) Math.atan2(dir.x, dir.z)));
        pose.mulPose(com.mojang.math.Axis.XP.rotation((float) Math.toRadians(38) - up));
        pose.scale(size, size, size);
        GearRender.draw(stack, LIGHT_FIST, pose, buffers, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static Vec3 around(Vec3 n, double a, double d) {
        Vec3 r = n.cross(Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(n);
        return r.scale(Math.cos(a) * d).add(u.scale(Math.sin(a) * d));
    }

    private static void ringLook(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 c, Vec3 n, int color, double r, float left) {
        if (left <= 0.02f) return;
        n = n.normalize();
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        Vec3 at = c.subtract(camera.getPosition());
        double wide = 0.12 + 0.5 * r * 0.25 * left;
        int in = (int) (170 * left) << 24 | color, edge = (int) (230 * left) << 24 | 0xFFFFFF;
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20, b = (i + 1) * Math.PI / 20;
            quad(vc, m, color & 0xFFFFFF, in, at.add(around(n, a, Math.max(0, r - wide))), at.add(around(n, a, r)), at.add(around(n, b, r)), at.add(around(n, b, Math.max(0, r - wide))));
            quad(vc, m, edge, edge, at.add(around(n, a, r)), at.add(around(n, a, r + 0.035)), at.add(around(n, b, r + 0.035)), at.add(around(n, b, r)));
        }
    }

    /** Corners: inner a, outer a, outer b, inner b. */
    private static void quad(VertexConsumer vc, Matrix4f m, int inner, int outer, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        vc.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(inner);
        vc.addVertex(m, (float) b.x, (float) b.y, (float) b.z).setColor(outer);
        vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(outer);
        vc.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(inner);
    }

    private static void stretch(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 from, Vec3 goal, ItemStack stack, float k, Player p) {
        // out fast, then snapping back
        double far = k < 0.3 ? k / 0.3 : 1 - Math.pow((k - 0.3) / 0.7, 1.6);
        Vec3 to = from.lerp(goal, Math.max(0.04, far)), way = to.subtract(from);
        double length = way.length();
        if (length < 0.1) return;
        Vec3 dir = way.scale(1 / length), up = around(dir, Math.PI / 2, 1);
        int n = Math.max(2, (int) (length / 0.45)), light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(from));
        Vec3 last = from;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n, wobble = Math.sin(t * Math.PI) * Math.sin(t * 9 - k * 14) * 0.12 * k;
            Vec3 now = from.lerp(to, t).add(up.scale(wobble)), d = now.subtract(last);
            piece(pose, buffers, stack, RUBBER, last.add(now).scale(0.5), d.normalize(), camera.getPosition(), light, 1f, (float) (d.length() * 4 * 1.06));
            last = now;
        }
        piece(pose, buffers, stack, RUBBER_FIST, to, dir, camera.getPosition(), light, 1.5f, 1.5f);
    }

    /** A model that points up (+Y), pointed that way. */
    private static void piece(PoseStack pose, MultiBufferSource buffers, ItemStack stack, ModelResourceLocation model, Vec3 at, Vec3 dir, Vec3 cam, int light, float wide, float tall) {
        pose.pushPose();
        pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z));
        pose.scale(wide, tall, wide);
        GearRender.draw(stack, model, pose, buffers, light);
        pose.popPose();
    }

    private static void dome(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, float partial) {
        Loadout l = Loadout.of(p);
        if (!l.isOn(Abilities.LIGHT_DOME)) { DOMES.remove(p.getId()); return; }
        float age = p.tickCount + partial - DOMES.computeIfAbsent(p.getId(), k -> p.tickCount);
        int color = GearItem.glow(l, l.gear(GearSlot.RIGHT_WRIST).is(ModContent.LIGHT_RING.get()) ? GearSlot.RIGHT_WRIST : GearSlot.LEFT_WRIST, 0x5CFF9A);
        Vec3 feet = p == Minecraft.getInstance().player ? VRClient.feet(Minecraft.getInstance().player, partial) : p.getPosition(partial);
        sphere(pose, buffers, camera, feet.add(0, 1, 0), HeroAbilities.DOME * (1 - Math.pow(1 - Mth.clamp(age / 8, 0, 1), 3)), color, 34, age, true);
    }

    /** Panes of light. lines: with bright edges. */
    static void sphere(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 c, double r, int color, int alpha, float age, boolean lines) {
        if (r < 0.01) return;
        int rows = lines ? 8 : 6, cols = lines ? 14 : 10;
        Vec3 at = c.subtract(camera.getPosition());
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        for (int i = 0; i < rows; i++) for (int j = 0; j < cols; j++) {
            double a = Math.PI * i / rows, b = Math.PI * (i + 1) / rows, s = Math.PI * 2 * j / cols + age * 0.006, t = Math.PI * 2 * (j + 1) / cols + age * 0.006;
            int shine = Mth.clamp((int) (alpha * (1 + 0.5 * Math.sin(age * 0.12 + i * 1.3 + j * 0.9))), 5, 255) << 24 | color;
            Vec3 q1 = ball(a, s, r), q2 = ball(b, s, r), q3 = ball(b, t, r), q4 = ball(a, t, r);
            quad(vc, m, shine, shine, at.add(q1), at.add(q2), at.add(q3), at.add(q4));
        }
        if (lines) for (int i = 1; i < rows; i++) for (int j = 0; j < cols; j++) {
            double a = Math.PI * i / rows, b = Math.PI * (i + 1) / rows, s = Math.PI * 2 * j / cols + age * 0.006, t = Math.PI * 2 * (j + 1) / cols + age * 0.006;
            Beams.ribbon(buffers, pose, camera, c.add(ball(a, s, r)), c.add(ball(a, t, r)), 0.012f, 0x90000000 | color);
            Beams.ribbon(buffers, pose, camera, c.add(ball(a, s, r)), c.add(ball(b, s, r)), 0.012f, 0x90000000 | color);
        }
    }

    private static Vec3 ball(double down, double round, double r) { return new Vec3(Math.sin(down) * Math.cos(round) * r, Math.cos(down) * r, Math.sin(down) * Math.sin(round) * r); }

    /** The player drawn again beside themselves, so clones do exactly what they do. */
    private static void clones(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        if (CLONES.isEmpty() || noClones) return;
        CLONES.entrySet().removeIf(e -> !(mc.level.getEntity(e.getKey()) instanceof Player p) || p.tickCount > e.getValue().until);
        for (var e : CLONES.entrySet()) {
            Player p = (Player) mc.level.getEntity(e.getKey());
            float yaw = Mth.rotLerp(partial, p.yRotO, p.getYRot()), body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial);
            for (int i = 0; i < e.getValue().n; i++) {
                Vec3 at = feet.add(HeroAbilities.standing(body, i)).subtract(camera.getPosition());
                try {
                    mc.getEntityRenderDispatcher().render(p, at.x, at.y, at.z, yaw, partial, pose, buffers, LevelRenderer.getLightColor(p.level(), p.blockPosition().above()));
                } catch (Throwable t) {
                    HeroVR.LOG.error("Can't draw clones", t);
                    noClones = true;
                    return;
                }
            }
        }
    }
}
