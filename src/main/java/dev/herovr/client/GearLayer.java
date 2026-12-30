package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.client.suit.SuitLooks;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Worn gear on player models. Keep the one-argument constructor: Vivecraft uses it to copy this onto its own VR models. */
public class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    private static final java.util.Map<Integer, float[]> WINGS = new java.util.HashMap<>();

    /** How far open the wings are: folded on the ground, wide in the air, and down hard on a flap. */
    private static float spread(AbstractClientPlayer p, float partial) {
        float time = p.tickCount + partial, want = Loadout.of(p).isOn(dev.herovr.ability.Abilities.BLAZE_GLIDE) && !p.onGround() ? 1.3f : 0.5f;
        if (WINGS.size() > 100) WINGS.clear();
        float[] w = WINGS.computeIfAbsent(p.getId(), k -> new float[]{want, time});
        float dt = Mth.clamp(time - w[1], 0, 5);
        w[1] = time;
        w[0] += (want - w[0]) * (1 - (float) Math.exp(-dt * 0.35f));
        float flap = dev.herovr.client.anim.Anims.flapping(p, time);
        return w[0] * (1 - 0.45f * flap) + (want > 1 ? Mth.sin(time * 0.12f) * 0.05f : 0);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbAmount, float partial, float age, float headYaw, float headPitch) {
        Loadout l = SuitLooks.loadout(p);
        if (!p.isInvisible() && !p.isSpectator()) dev.herovr.client.mech.MechLooks.layer(getParentModel(), pose, buffers, light, p, l, partial);
        if (p.isInvisible() || l.isBare() || !l.showsGear()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        // your own hands and face are drawn (or left out) separately when you look through your own eyes in VR
        boolean ownEyes = p == Minecraft.getInstance().player && VRClient.ownEyes();
        if (!ownEyes) for (Side side : Side.values()) {
            pose.pushPose();
            model.translateToHand(side.arm(), pose);
            GearRender.onArm(l, side, pose, buffers, light, 1f, false);
            pose.popPose();
        }
        for (GearSlot slot : GearSlot.values()) {
            ItemStack stack = l.gear(slot);
            if (slot.side != null || slot == GearSlot.SUIT || !(stack.getItem() instanceof GearItem)) continue;
            if (slot == GearSlot.HEAD && ownEyes || l.builtIn(slot)) continue;
            if (stack.is(ModContent.HOVERBOARD.get()) && l.isOn(dev.herovr.ability.Abilities.HOVERBOARD)) continue; // it's under your feet
            if (stack.is(ModContent.PINWHEEL_CAP.get()) && l.isOn(dev.herovr.ability.Abilities.CAP_TOSS)) continue; // it's out there
            pose.pushPose();
            switch (slot.type) {
                case HEAD -> {
                    model.head.translateAndRotate(pose);
                    pose.translate(0, -4 / 16f, 0);
                }
                case BELT -> {
                    model.body.translateAndRotate(pose);
                    pose.translate(0, 11 / 16f, 0);
                }
                case TOME -> { // on the back of the hip
                    model.body.translateAndRotate(pose);
                    pose.translate(1.8f / 16f, 10.5f / 16f, 3.4f / 16f);
                    pose.mulPose(Axis.ZP.rotationDegrees(12));
                }
                default -> {
                    model.body.translateAndRotate(pose);
                    pose.translate(0, 0, 2 / 16f);
                    if (stack.is(ModContent.BLAZE_WINGS.get())) {
                        pose.translate(0, 2 / 16f, 0);
                        pose.scale(spread(p, partial), 1, 1);
                    } else if (stack.is(ModContent.CLOAK.get()) || stack.is(ModContent.SHADOW_CAPE.get()) || stack.is(ModContent.COMET_MANTLE.get()) || stack.is(ModContent.STORM_CAPE.get())) {
                        double dx = p.getX() - p.xo, dy = p.getY() - p.yo, dz = p.getZ() - p.zo;
                        float speed = (float) Math.sqrt(dx * dx + dz * dz), wave = Mth.sin((p.tickCount + partial) * 0.15f) * 3;
                        pose.mulPose(Axis.XP.rotationDegrees(Mth.clamp(6 + speed * 70 - (float) dy * 40 + wave * (1 + speed * 2), 3, 95)));
                    }
                }
            }
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            GearRender.draw(stack, pose, buffers, light);
            pose.popPose();
        }
    }
}
