package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.mixin.ArmRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Flat screen: you see both arms when they wear something, and they move: up along a web, forward when firing, in front
 * of you with the shield. (In VR your arms are your arms.)
 */
public final class FirstPersonArms {
    private FirstPersonArms() {}

    private static final class Arm { float raise, lastRaise, kick, lastKick, guard, lastGuard, show, lastShow; }

    private static final Arm[] ARMS = {new Arm(), new Arm()};

    /** Something just fired from this side. */
    public static void kick(Side side) { ARMS[side.ordinal()].kick = 1; }

    static void tick(LocalPlayer p) {
        Loadout l = Loadout.of(p);
        for (Side side : Side.values()) {
            Arm a = ARMS[side.ordinal()];
            a.lastRaise = a.raise; a.lastKick = a.kick; a.lastGuard = a.guard; a.lastShow = a.show;
            Ability now = PowerInput.active(side);
            boolean guard = now == Abilities.SHIELD_THROW && !l.isOn(now), web = Swing.LINES[side.ordinal()].on();
            a.raise += ((now != null && !guard || web ? 1 : 0) - a.raise) * 0.35f;
            a.guard += ((guard ? 1 : 0) - a.guard) * 0.4f;
            a.kick *= 0.62f;
            a.show += ((l.item(GearSlot.wrist(side)) != null ? 1 : 0) - a.show) * 0.3f;
        }
    }

    static void render(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || VRClient.active() || p.isInvisible() || p.isScoping() || !e.getItemStack().isEmpty()) return;
        Side main = Side.of(p.getMainArm());
        boolean mainHand = e.getHand() == InteractionHand.MAIN_HAND;
        Side side = mainHand ? main : main.opposite();
        Arm a = ARMS[side.ordinal()];
        float t = e.getPartialTick(), show = Mth.lerp(t, a.lastShow, a.show);
        if (Loadout.of(p).item(GearSlot.wrist(side)) == null) return; // nothing special about this arm
        // a map takes both hands
        if (p.getMainHandItem().is(net.minecraft.world.item.Items.FILLED_MAP)) return;
        e.setCanceled(true);
        float raise = Mth.lerp(t, a.lastRaise, a.raise), kick = Mth.lerp(t, a.lastKick, a.kick), guard = Mth.lerp(t, a.lastGuard, a.guard);
        float out = side == Side.RIGHT ? 1 : -1, time = p.tickCount + t;
        float breathe = Mth.sin(time * 0.07f + out) * 0.008f, shake = raise * Mth.sin(time * 2.1f) * 0.004f;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(0, breathe + shake - (1 - show) * 0.6f - (mainHand ? 0 : 0.04f), 0);
        // reaching forward and up
        pose.translate(-0.10f * out * raise, 0.16f * raise, -0.22f * raise);
        // recoil: back and up, then settles
        pose.translate(0, 0.05f * kick, 0.28f * kick);
        pose.mulPose(Axis.XP.rotationDegrees(14 * kick));
        // shield across the body
        pose.translate(-0.42f * out * guard, 0.10f * guard, -0.12f * guard);
        pose.mulPose(Axis.YP.rotationDegrees(24 * out * guard));
        ((ArmRenderer) mc.gameRenderer.itemInHandRenderer).herovr$arm(pose, e.getMultiBufferSource(), e.getPackedLight(), e.getEquipProgress(), e.getSwingProgress(), side.arm());
        pose.popPose();
    }
}
