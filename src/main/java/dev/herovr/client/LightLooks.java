package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The lights that go round somebody (ability/LightAbilities.FollowLights). */
final class LightLooks {
    private LightLooks() {}

    private static final ModelResourceLocation WISP = ModelResourceLocation.standalone(HeroVR.id("worn/wisp"));
    static final List<ModelResourceLocation> MODELS = List.of(WISP);

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : mc.level.players()) {
            Loadout l = Loadout.of(p);
            if (!l.isOn(Abilities.FOLLOW_LIGHTS) || p.isInvisible() || p.isSpectator()) continue;
            ItemStack stack = l.gear(GearSlot.HEAD);
            if (stack.isEmpty()) stack = ModContent.PRISM_HALO.toStack();
            int glow = GearItem.colors(stack).glow();
            Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial);
            float time = p.tickCount + partial;
            double s = p.getScale();
            for (int i = 0; i < 3; i++) {
                // wide and a bit above the eyes, so your own don't sit in your view
                double a = time * 0.035 + i * Math.PI * 2 / 3, r = (1.05 + 0.12 * Math.sin(time * 0.05 + i * 2)) * s;
                Vec3 at = feet.add(Math.cos(a) * r, (p.getEyeHeight() / s + 0.42 + 0.14 * Math.sin(time * 0.07 + i * 2.1)) * s, Math.sin(a) * r), o = at.subtract(camera.getPosition());
                float size = (float) (0.55 * s);
                pose.pushPose();
                pose.translate(o.x, o.y, o.z);
                pose.mulPose(Axis.YP.rotationDegrees(time * 3 + i * 40));
                pose.mulPose(Axis.XP.rotationDegrees(time * 2.1f + i * 70));
                pose.scale(size, size, size);
                GearRender.draw(stack, WISP, pose, buffers, LightTexture.FULL_BRIGHT);
                pose.popPose();
                Vec3 back = feet.add(Math.cos(a - 0.35) * r, at.y - feet.y, Math.sin(a - 0.35) * r);
                Beams.ribbon(buffers, pose, camera, at, at.lerp(back, 0.55), 0.028f, 0x70000000 | glow);
                Beams.ribbon(buffers, pose, camera, at.add(0, -0.11 * s, 0), at.add(0, 0.11 * s, 0), (float) (0.085 * s), 0x38000000 | glow);
            }
        }
    }
}
