package dev.herovr.client;

import dev.herovr.ability.Abilities;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Notices real punches, ground slams and claps while you wear strength bracers in VR. No buttons. */
final class Gestures {
    private Gestures() {}

    private static final int[] WAIT = new int[2];
    private static int clapWait;

    static void tick(LocalPlayer p) {
        for (int i = 0; i < 2; i++) if (WAIT[i] > 0) WAIT[i]--;
        if (clapWait > 0) clapWait--;
        if (!VRClient.standing() || p.isSpectator() || net.minecraft.client.Minecraft.getInstance().screen != null || dev.herovr.client.wheel.VrWheel.isOpen()) return;
        overhead(p);
        cores(p);
        axe(p);
        hammer(p);
        Loadout l = Loadout.of(p);
        if (!l.powers()) return;
        boolean left = l.provides(Abilities.POWER_PUNCH, Side.LEFT), right = l.provides(Abilities.POWER_PUNCH, Side.RIGHT);
        if (!left && !right) return;
        float scale = VRClient.worldScale();
        Aim hl = VRClient.hand(Side.LEFT), hr = VRClient.hand(Side.RIGHT), head = VRClient.head();
        if (hl == null || hr == null || head == null) return;
        Vec3 vl = VRClient.handVelocity(Side.LEFT).scale(1 / scale), vr = VRClient.handVelocity(Side.RIGHT).scale(1 / scale);

        // hands meeting, fast
        Vec3 gap = hr.pos().subtract(hl.pos()).scale(1 / scale);
        double closing = gap.lengthSqr() < 1e-6 ? 0 : vl.subtract(vr).dot(gap.normalize());
        if (clapWait == 0 && gap.length() < 0.24 && closing > 0.11) {
            clapWait = 16;
            WAIT[0] = WAIT[1] = 8;
            send(2, left ? Side.LEFT : Side.RIGHT, hl.pos().lerp(hr.pos(), 0.5), head.dir(), (closing - 0.11) / 0.2);
            return;
        }
        for (Side side : Side.values()) {
            int i = side.ordinal();
            if (WAIT[i] > 0 || !(side == Side.LEFT ? left : right) || !p.getItemInHand(VR.handOf(p, side)).isEmpty()) continue;
            Aim h = side == Side.LEFT ? hl : hr;
            Vec3 v = side == Side.LEFT ? vl : vr;
            double speed = v.length();
            if (speed < 0.13) continue;
            Vec3 way = v.scale(1 / speed);
            BlockPos under = BlockPos.containing(h.pos().subtract(0, 0.35 * scale, 0));
            boolean ground = h.pos().y - p.getY() < 0.55 * scale || !p.level().getBlockState(under).getCollisionShape(p.level(), under).isEmpty();
            if (way.y < -0.8 && ground) {
                WAIT[i] = 16;
                send(1, side, h.pos(), way, (speed - 0.13) / 0.2);
            } else if (way.dot(h.dir()) > 0.6) {
                WAIT[i] = 8;
                send(0, side, h.pos(), way, (speed - 0.13) / 0.2);
            }
        }
    }

    private static int pushed, calling;
    private static final int[] SWUNG = new int[2];

    /** A star core in one hand, brought to what you wear on the other arm or your head: it clicks in. */
    private static void cores(LocalPlayer p) {
        if (pushed > 0) { pushed--; return; }
        Aim head = VRClient.head();
        double s = VRClient.worldScale();
        for (Side hand : Side.values()) {
            if (!(p.getItemInHand(VR.handOf(p, hand)).getItem() instanceof dev.herovr.cosmic.CoreItem c)) continue;
            Aim me = VRClient.hand(hand), arm = VRClient.hand(hand.opposite());
            if (me == null || arm == null || head == null) return;
            Loadout l = Loadout.of(p);
            boolean wrist = me.pos().distanceTo(arm.pos().subtract(arm.dir().scale(0.1 * s))) < 0.2 * s && dev.herovr.cosmic.CoreDevice.room(l.own(dev.herovr.gear.GearSlot.wrist(hand.opposite())), c.core);
            boolean brow = me.pos().distanceTo(head.pos()) < 0.24 * s && dev.herovr.cosmic.CoreDevice.room(l.own(dev.herovr.gear.GearSlot.HEAD), c.core);
            if (!wrist && !brow) continue;
            pushed = 15;
            PacketDistributor.sendToServer(new Net.Gesture(3, hand.opposite(), me.pos(), me.dir(), wrist ? 0 : 1));
            return;
        }
    }

    /** Swing it for real; and when it's away, an open hand held up calls it. */
    private static void axe(LocalPlayer p) {
        Loadout l = Loadout.of(p);
        Aim head = VRClient.head();
        if (head == null || !l.powers()) return;
        double s = VRClient.worldScale();
        for (Side side : Side.values()) {
            int i = side.ordinal();
            if (SWUNG[i] > 0) SWUNG[i]--;
            boolean mjolnir = l.gear(dev.herovr.gear.GearSlot.wrist(side)).is(dev.herovr.gear.ModContent.MJOLNIR.get());
            if (mjolnir ? l.isOn(Abilities.HAMMER_THROW) || l.isOn(Abilities.HAMMER_TUCK) : !l.gear(dev.herovr.gear.GearSlot.wrist(side)).is(dev.herovr.gear.ModContent.STORM_AXE.get())) continue;
            Aim h = VRClient.hand(side);
            if (h == null) return;
            if (!mjolnir && l.isOn(Abilities.AXE_THROW)) {
                calling = h.pos().y > head.pos().y + 0.08 * s ? calling + 1 : 0;
                if (calling > 0) VRClient.rumble(side, 0.05f, 0.15f + 0.1f * calling);
                if (calling == 5) PacketDistributor.sendToServer(new Net.Gesture(5, side, h.pos(), h.dir(), 1));
                return;
            }
            Vec3 v = VRClient.handVelocity(side).scale(1 / s);
            if (SWUNG[i] > 0 || v.length() < 0.12 || PowerInput.active(side) != null || Motions.waiting(side)) continue;
            SWUNG[i] = 9;
            VRClient.trace("swung " + h.pos() + " " + v);
            PacketDistributor.sendToServer(new Net.Gesture(4, side, h.pos(), v.normalize(), (float) Math.clamp((v.length() - 0.12) / 0.15 + 0.3, 0.3, 1)));
        }
    }

    private static final int[] OUT = new int[2], JUST = new int[2];

    /** Your arm ends up out straight after a throw, too: that isn't a call yet. */
    static void threw(Side side) { JUST[side.ordinal()] = 12; }

    /** An empty hand held out straight and still calls Mjölnir. Whether it comes is up to the server: you have to be worthy. */
    private static final int[] GRIPS = new int[2];
    private static final boolean[] GRIPPED = new boolean[2];

    private static void hammer(LocalPlayer p) {
        VRClient.buttons(GRIPS);
        for (Side side : Side.values()) { // take hold of it where it lies
            int i = side.ordinal();
            boolean grip = (GRIPS[i] & 2) != 0;
            Aim h = VRClient.hand(side);
            if (grip && !GRIPPED[i] && h != null) for (var e : p.level().getEntitiesOfClass(dev.herovr.entity.MjolnirEntity.class, new net.minecraft.world.phys.AABB(h.pos(), h.pos()).inflate(0.5 * VRClient.worldScale())))
                if (e.lies()) { net.minecraft.client.Minecraft.getInstance().gameMode.interact(p, e, VR.handOf(p, side)); break; }
            GRIPPED[i] = grip;
        }
        Loadout l = Loadout.of(p);
        Side worn = dev.herovr.ability.Hammer.side(p);
        Aim head = VRClient.head();
        if (head == null) return;
        double s = VRClient.worldScale();
        for (Side side : Side.values()) {
            int i = side.ordinal();
            if (JUST[i] > 0) { JUST[i]--; OUT[i] = 8; continue; }
            Aim h = VRClient.hand(side);
            boolean straight = h != null && dev.herovr.vr.Motion.reaching(head.pos(), head.dir(), h.pos(), h.dir(), side, s);
            if (!straight) { OUT[i] = 0; continue; }
            boolean could = (worn == null && dev.herovr.ability.Hammer.free(p, side) || worn == side && (l.isOn(Abilities.HAMMER_THROW) || l.isOn(Abilities.HAMMER_TUCK))) && p.getItemInHand(VR.handOf(p, side)).isEmpty() && PowerInput.active(side) == null && (worn != null || !Motions.waiting(side));
            if (!could) { OUT[i] = 8; continue; } // busy with something else: lower it first
            if (OUT[i] < 8 && VRClient.handVelocity(side).length() >= 0.05 * s) { OUT[i] = 0; continue; }
            OUT[i]++;
            if (worn != null && OUT[i] < 8) VRClient.rumble(side, 0.05f, 0.1f + 0.08f * OUT[i]);
            if (OUT[i] != 8) continue; // once, until you lower it
            VRClient.trace("reached out " + side);
            PacketDistributor.sendToServer(new Net.Gesture(6, side, h.pos(), h.dir(), 1));
        }
    }

    private static int raised;

    /** Both hands high over your head with a full meter: hold them there and it comes out. */
    private static void overhead(LocalPlayer p) {
        Aim l = VRClient.hand(Side.LEFT), r = VRClient.hand(Side.RIGHT), head = VRClient.head();
        float s = VRClient.worldScale();
        boolean up = dev.herovr.ability.HeroMeter.mine >= dev.herovr.ability.HeroMeter.FULL && l != null && r != null && head != null
            && l.pos().y > head.pos().y + 0.16 * s && r.pos().y > head.pos().y + 0.16 * s;
        raised = up ? raised + 1 : 0;
        if (!up) return;
        for (Side side : Side.values()) VRClient.rumble(side, 0.06f, Math.min(1, 0.2f + raised * 0.05f));
        if (raised == 14) HeroVRClient.surge(p);
    }

    private static void send(int kind, Side side, Vec3 pos, Vec3 dir, double strength) {
        PacketDistributor.sendToServer(new Net.Gesture(kind, side, pos, dir, (float) Math.clamp(strength, 0.15, 1)));
    }
}
