package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.gear.ModContent;
import dev.herovr.net.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Bony arms that reach out of the ground, close round whoever is there, and go back down (ability/BoneAbilities). */
final class GraveHands {
    private GraveHands() {}

    private static ModelResourceLocation model(String n) { return ModelResourceLocation.standalone(HeroVR.id("worn/" + n)); }
    private static final ModelResourceLocation ARM = model("grave_arm"), FINGERS = model("grave_fingers"), THUMB = model("grave_thumb");
    static final List<ModelResourceLocation> MODELS = List.of(ARM, FINGERS, THUMB);

    private static final class Running { final Net.Show s; int age; Running(Net.Show s) { this.s = s; } }
    private static final List<Running> ALL = new ArrayList<>();

    static void receive(Net.Show s) { ALL.add(new Running(s)); }
    static void tick() { ALL.removeIf(r -> ++r.age >= r.s.size()); }
    static void clear() { ALL.clear(); }

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (ALL.isEmpty()) return;
        ItemStack stack = ModContent.BONE_SUIT.toStack();
        for (Running r : ALL) {
            float t = r.age + partial, life = r.s.size();
            var who = mc.level.getEntity(r.s.id());
            double wide = r.s.b().x;
            boolean loose = r.s.id() < 0; // nobody to hold: they grope about
            int n = loose ? wide < 1 ? 2 : 7 : wide > 0.8 ? 8 : 5;
            float size = who == null ? 1 : Mth.clamp(who.getBbHeight() / 1.8f, 0.55f, 1.7f);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(r.s.a().add(0, 0.3, 0)));
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + (i * 0.37 % 0.5) + r.s.a().x, far = loose ? wide * (0.4 + 0.6 * (i * 0.618 % 1)) : wide;
                float up = Mth.clamp((t - i * 0.9f) / 6, 0, 1), down = Mth.clamp((life - t) / 7, 0, 1), out = up * up * (3 - 2 * up) * down;
                if (out <= 0) continue;
                float grip = loose ? 0.35f + 0.35f * Mth.sin(t * 0.45f + i * 1.9f) : Mth.clamp((t - 7 - i * 0.6f) / 3, 0, 1) * down;
                Vec3 o = r.s.a().add(Math.cos(a) * far, 0, Math.sin(a) * far).subtract(camera.getPosition());
                pose.pushPose();
                pose.translate(o.x, o.y, o.z);
                pose.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - a))); // its palm towards the middle: -Z
                // they strain once they've got hold
                pose.mulPose(Axis.XP.rotationDegrees(loose ? 14 * Mth.sin(t * 0.21f + i) : 6 - 26 * grip + 2.5f * Mth.sin(t * 0.9f + i * 2)));
                pose.mulPose(Axis.ZP.rotationDegrees(9 * Mth.sin(i * 2.3f + (loose ? t * 0.17f : 0))));
                float s = size * (0.92f + 0.2f * (i * 0.618f % 1));
                pose.scale(s, s, s);
                pose.translate(0, -0.95 * (1 - out), 0);
                GearRender.draw(stack, ARM, pose, buffers, light);
                pose.translate(0, 13.2 / 16, 0); // the knuckles
                pose.pushPose();
                pose.mulPose(Axis.XP.rotationDegrees(-8 - 72 * grip));
                GearRender.draw(stack, FINGERS, pose, buffers, light);
                pose.popPose();
                pose.translate(0, -2.4 / 16, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-10 - 45 * grip));
                GearRender.draw(stack, THUMB, pose, buffers, light);
                pose.popPose();
            }
        }
    }
}
