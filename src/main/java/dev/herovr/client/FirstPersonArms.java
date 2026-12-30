package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.client.anim.Anims;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.mixin.ArmRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Flat screen: you see both arms when they wear something or an ability moves them, and client/anim says how they move.
 * (In VR your arms are your arms.)
 */
public final class FirstPersonArms {
    private FirstPersonArms() {}

    private static final float[] SHOW = new float[2], LAST = new float[2];

    static void tick(LocalPlayer p) {
        Loadout l = Loadout.of(p);
        for (Side side : Side.values()) {
            int i = side.ordinal();
            LAST[i] = SHOW[i];
            SHOW[i] += ((l.item(GearSlot.wrist(side)) != null || dev.herovr.client.mech.MechLooks.on(p, side) || Anims.moves(p, side) ? 1 : 0) - SHOW[i]) * 0.4f;
        }
    }

    static void render(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || VRClient.active() || p.isInvisible() || p.isScoping()) return;
        // a map takes both hands
        if (p.getMainHandItem().is(Items.FILLED_MAP)) return;
        Side main = Side.of(p.getMainArm());
        boolean mainHand = e.getHand() == InteractionHand.MAIN_HAND, empty = e.getItemStack().isEmpty();
        Side side = mainHand ? main : main.opposite();
        float t = e.getPartialTick(), show = Mth.lerp(t, LAST[side.ordinal()], SHOW[side.ordinal()]);
        boolean moves = Anims.moves(p, side);
        // vanilla draws a bare main arm itself, and items in hand stay as they are unless this very arm is doing something
        boolean bare = Loadout.of(p).item(GearSlot.wrist(side)) == null && !dev.herovr.client.mech.MechLooks.on(p, side);
        if (!moves && (!empty || bare && show < 0.05f)) return;
        if (!moves && mainHand && bare) return;
        e.setCanceled(true);
        float[] a = Anims.firstPerson(p, side, t);
        float hidden = mainHand && empty ? 0 : 1 - show;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        float[] held = dev.herovr.client.magic.Drawing.steady() ? null : dev.herovr.client.wii.Wii.arm(side);
        if (held != null) { // the arm goes where the remote does
            pose.mulPose(Axis.YP.rotationDegrees(-held[0] * 0.75f));
            pose.mulPose(Axis.XP.rotationDegrees(held[1] * 0.75f));
            pose.mulPose(Axis.ZP.rotationDegrees(-held[2] * 0.12f));
        }
        pose.translate(a[0], a[1] + Mth.sin((p.tickCount + t) * 0.07f + side.ordinal() * 2) * 0.008f - hidden * 0.6f - (mainHand ? 0 : 0.04f), a[2]);
        pose.mulPose(Axis.XP.rotationDegrees(a[3]));
        pose.mulPose(Axis.YP.rotationDegrees(a[4]));
        pose.mulPose(Axis.ZP.rotationDegrees(a[5]));
        ((ArmRenderer) mc.gameRenderer.itemInHandRenderer).herovr$arm(pose, e.getMultiBufferSource(), e.getPackedLight(), empty ? e.getEquipProgress() : 0, moves ? 0 : e.getSwingProgress(), side.arm());
        pose.popPose();
    }
}
