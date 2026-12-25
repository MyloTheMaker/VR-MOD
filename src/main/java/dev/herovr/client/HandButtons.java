package dev.herovr.client;

import dev.herovr.ability.Abilities;
import dev.herovr.client.wheel.VrWheel;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What a hand's trigger or grip does in VR. Vivecraft gives each hand its own "interact" button, but only while something
 * wants it. These three do, in this order: your other wrist (opens the wheel), a shield on your back (grab it), and
 * otherwise the power on that hand. Real blocks and creatures you reach into come before the power, so doors still work.
 */
public enum HandButtons {
    WRIST_WHEEL {
        @Override
        public boolean wants(LocalPlayer p, Side side, Vec3 at) {
            if (Loadout.of(p).isBare()) return false;
            Aim other = VRClient.hand(side.opposite());
            if (other == null) return false;
            float s = VRClient.worldScale();
            return other.pos().subtract(other.dir().scale(0.12 * s)).distanceTo(at) < 0.13 * s;
        }

        @Override public boolean press(LocalPlayer p, Side side) { return VrWheel.open(side, side.opposite()); }
        @Override public void release(Side side) { VrWheel.close(true); }
    },
    BACK_GRAB {
        @Override
        public boolean wants(LocalPlayer p, Side side, Vec3 at) {
            Loadout l = Loadout.of(p);
            if (!l.powers() || !empty(p, side) || !l.provides(Abilities.SHIELD_THROW, side) || l.isOn(Abilities.SHIELD_THROW)) return false;
            Aim head = VRClient.head();
            if (head == null) return false;
            float s = VRClient.worldScale();
            Vec3 to = at.subtract(head.pos()), fwd = new Vec3(head.dir().x, 0, head.dir().z);
            return fwd.lengthSqr() > 1e-4 && to.length() < 0.5 * s && to.y > -0.4 * s && to.dot(fwd.normalize()) < -0.03 * s;
        }

        @Override public boolean press(LocalPlayer p, Side side) { PowerInput.vrPress(side, Abilities.SHIELD_THROW); return true; }
        @Override public void release(Side side) { PowerInput.vrRelease(side); }
    },
    POWER {
        @Override
        public boolean wants(LocalPlayer p, Side side, Vec3 at) {
            Loadout l = Loadout.of(p);
            return l.powers() && empty(p, side) && l.selected(side) != null && !p.isSpectator();
        }

        @Override public boolean press(LocalPlayer p, Side side) { PowerInput.vrPress(side, null); return true; }
        @Override public void release(Side side) { PowerInput.vrRelease(side); }
    };

    public abstract boolean wants(LocalPlayer p, Side side, Vec3 handPos);
    public abstract boolean press(LocalPlayer p, Side side);
    public abstract void release(Side side);

    private static boolean empty(LocalPlayer p, Side side) { return p.getItemInHand(dev.herovr.vr.VR.handOf(p, side)).isEmpty(); }
}
