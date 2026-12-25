package dev.herovr.client;

import dev.herovr.client.wheel.VrWheel;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What a hand's trigger or grip does in VR. Vivecraft gives each hand its own "interact" button, but only while something
 * wants it. These do, in this order: an open wheel (pick), your other wrist
 * (quick wheel), your chest (wheel that stays), and otherwise the power on that hand. Real blocks and creatures you reach into come before the power, so doors still work.
 */
public enum HandButtons {
    /** The staying wheel is open: a squeeze picks. */
    WHEEL_PICK {
        @Override public boolean wants(LocalPlayer p, Side side, Vec3 at) { return VrWheel.stays(); }
        @Override public boolean press(LocalPlayer p, Side side) { VrWheel.squeeze(p, side); return true; }
        @Override public void release(Side side) {}
    },
    WRIST_WHEEL {
        @Override
        public boolean wants(LocalPlayer p, Side side, Vec3 at) {
            if (Loadout.of(p).isBare()) return false;
            Aim other = VRClient.hand(side.opposite());
            if (other == null) return false;
            float s = VRClient.worldScale();
            return other.pos().subtract(other.dir().scale(0.12 * s)).distanceTo(at) < 0.17 * s;
        }

        @Override public boolean press(LocalPlayer p, Side side) { return VrWheel.open(side, side.opposite()); }
        @Override public void release(Side side) { VrWheel.close(true); }
    },
    /** Grab your chest: the wheel opens and stays open, no holding. */
    CHEST_WHEEL {
        @Override
        public boolean wants(LocalPlayer p, Side side, Vec3 at) {
            Aim head = VRClient.head();
            if (head == null || Loadout.of(p).isBare()) return false;
            float s = VRClient.worldScale();
            Vec3 fwd = new Vec3(head.dir().x, 0, head.dir().z);
            fwd = fwd.lengthSqr() < 1e-4 ? Vec3.ZERO : fwd.normalize();
            Vec3 chest = head.pos().add(fwd.scale(0.04 * s)).add(0, -0.42 * s, 0), off = at.subtract(chest).scale(1 / s);
            // about as wide as your chest, and close to it
            double ahead = off.dot(fwd);
            return off.y > -0.2 && off.y < 0.18 && ahead > -0.2 && ahead < 0.2 && off.subtract(fwd.scale(ahead)).multiply(1, 0, 1).length() < 0.18;
        }

        @Override public boolean press(LocalPlayer p, Side side) { return VrWheel.openFront(); }
        @Override public void release(Side side) {}
    },
    POWER {
        @Override
        public boolean wants(LocalPlayer p, Side side, Vec3 at) {
            Loadout l = Loadout.of(p);
            return l.powers() && empty(p, side) && (l.selected(side) != null || l.selected(side, true) != null) && !p.isSpectator();
        }

        @Override public boolean press(LocalPlayer p, Side side) { if (!Grip.press(p, side)) PowerInput.vrPress(side, false); return true; }
        @Override public void release(Side side) { if (Grip.armed(side)) Grip.release(side); else PowerInput.vrRelease(side, false); }
    };

    public abstract boolean wants(LocalPlayer p, Side side, Vec3 handPos);
    public abstract boolean press(LocalPlayer p, Side side);
    public abstract void release(Side side);

    private static final HandButtons[] LAST = new HandButtons[2];

    /** A small buzz when a hand arrives somewhere it could grab. */
    static void feel(LocalPlayer p) {
        for (Side side : Side.values()) {
            HandButtons now = null;
            Aim a = VRClient.standing() ? VRClient.hand(side) : null;
            if (a != null) for (HandButtons b : values()) if (b.wants(p, side, a.pos())) { now = b; break; }
            if (now != LAST[side.ordinal()] && (now == WRIST_WHEEL || now == CHEST_WHEEL)) VRClient.rumble(side, 0.04f, 0.5f);
            LAST[side.ordinal()] = now;
        }
    }

    private static boolean empty(LocalPlayer p, Side side) { return p.getItemInHand(dev.herovr.vr.VR.handOf(p, side)).isEmpty(); }
}
