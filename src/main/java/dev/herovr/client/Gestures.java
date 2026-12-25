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
