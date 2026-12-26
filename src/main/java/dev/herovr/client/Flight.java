package dev.herovr.client;

import dev.herovr.HeroConfig;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Recoil;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Movement for the flying powers, and keeping your speed after a swing instead of losing it to air drag. */
public final class Flight {
    private Flight() {}

    /** Vanilla air drag per tick, which we partly undo. */
    public static final double AIR = 0.91;
    private static int coasting, coastAge;
    private static boolean thrusting;
    private static int flew;

    /** Keep momentum until landing. */
    public static void coast() { coasting = 200; coastAge = 0; coastSpeed = 1e9; }
    /** How fast the last tick of that left you, sideways. */
    private static double coastSpeed;
    /** Repulsors or cloak, just now. */
    public static boolean flying() { return flew > 0; }
    public static boolean coasting() { return coasting > 0; }

    public static Vec3 drag(Vec3 v, double keep) { return new Vec3(v.x * keep / AIR, v.y, v.z * keep / AIR); }

    /** What vertical speed would be if gravity hadn't pulled last tick. */
    static double undoGravity(LocalPlayer p, double vy) { return vy / 0.98 + p.getGravity(); }

    public static void thrust(LocalPlayer p, Side side) {
        Aim hand = VRClient.standing() ? VRClient.hand(side) : null;
        Vec3 push;
        if (hand != null) {
            push = hand.dir().scale(-0.125); // away from where the hand points, so palms down = up
        } else {
            Vec3 look = p.getLookAngle();
            push = new Vec3(look.x * 0.055, 0.105 + Math.max(0, look.y) * 0.04, look.z * 0.055);
        }
        boolean up = dev.herovr.gear.Upgrades.on(p, side);
        double fast = dev.herovr.gear.Upgrades.speed(p, Abilities.REPULSOR_THRUST, side) * (up ? 1.1 : 1);
        push = push.scale(fast);
        Vec3 v = p.getDeltaMovement().add(push);
        if (p.onGround() && push.y > 0.03) v = v.add(0, 0.12, 0);
        double max = 1.7 * fast;
        if (v.length() > max) v = v.scale(max / v.length());
        p.setDeltaMovement(v);
        thrusting = true;
        VRClient.rumble(side, 0.05f, 0.35f);
    }

    /** The axe goes where you point it and takes you along. */
    static void ride(LocalPlayer p, Side side) {
        if (Loadout.of(p).isOn(Abilities.AXE_THROW)) return; // it isn't here
        Aim hand = VRClient.standing() ? VRClient.hand(side) : null;
        Vec3 way = hand != null ? hand.dir() : p.getLookAngle(), v = p.getDeltaMovement();
        if (p.onGround() && way.y > -0.2) v = v.add(0, 0.3, 0);
        double fast = dev.herovr.gear.Upgrades.speed(p, Abilities.AXE_RIDE, side);
        v = v.add(way.scale(0.15 * fast)).add(0, p.getGravity(), 0);
        v = v.scale(0.55).add(way.scale(v.length() * 0.45)); // it steers, too
        if (v.length() > 1.9 * fast) v = v.scale(1.9 * fast / v.length());
        p.setDeltaMovement(v);
        coast();
        thrusting = true;
        VRClient.rumble(side, 0.05f, 0.3f);
    }

    /** A repulsor blast throws you the other way. Both hands at once add up. */
    static void recoil(LocalPlayer p, Side side, float charge) {
        Aim head = VRClient.head();
        Vec3 look = head != null ? head.dir() : p.getLookAngle(), aim = PowerInput.aim(p, side).dir();
        Vec3 push = Recoil.push(look, aim, charge).scale(HeroConfig.REPULSOR_LAUNCH.get());
        if (push.lengthSqr() < 1e-4) return;
        Vec3 v = p.getDeltaMovement();
        if (push.y > 0.2 && v.y < 0) v = new Vec3(v.x, 0, v.z); // stops a fall first
        v = v.add(push);
        if (v.length() > 3.4) v = v.scale(3.4 / v.length());
        p.setDeltaMovement(v);
        if (Recoil.launches(look, aim)) coast();
        VRClient.rumble(side, 0.2f, 0.5f + 0.5f * charge);
    }

    /** After the abilities ran for this tick. */
    static void tick(LocalPlayer p) {
        boolean free = !p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying();
        if (Moves.tick(p, free) && !thrusting) { // wings or comet
            coasting = 0;
            flew = 5;
            return;
        }
        if (thrusting && free) p.setDeltaMovement(drag(p.getDeltaMovement(), 0.965));
        if (thrusting) p.fallDistance = 0;
        flew = thrusting || Loadout.of(p).isOn(Abilities.LEVITATE) && free ? 5 : Math.max(0, flew - 1);
        if (Loadout.of(p).isOn(Abilities.LEVITATE) && free && !thrusting && !Swing.swinging()) {
            coasting = 0;
            levitate(p);
        } else if (!free) {
            if (++coastAge > 3) coasting = 0; // a moment to get off the ground first
        } else if (coasting > 0 && !Swing.swinging() && !thrusting) {
            coasting--;
            Vec3 v = p.getDeltaMovement(), next = drag(v, 0.982);
            // this gives back what the air took. If another mod already did, you'd only ever get faster
            double most = Math.max(v.horizontalDistance(), coastSpeed), now = next.horizontalDistance();
            if (now > most) next = new Vec3(next.x * most / now, next.y, next.z * most / now);
            coastSpeed = next.horizontalDistance();
            p.setDeltaMovement(next);
        }
        thrusting = false;
    }

    private static void levitate(LocalPlayer p) {
        double up = dev.herovr.gear.Upgrades.speed(p, Abilities.LEVITATE) * (dev.herovr.gear.Upgrades.wears(p, dev.herovr.gear.ModContent.CLOAK.get()) ? 1.25 : 1);
        Vec3 v = p.getDeltaMovement();
        double want = (p.input.jumping ? 0.45 : p.input.shiftKeyDown ? -0.45 : 0) * up;
        double vy = undoGravity(p, v.y);
        vy += (want - vy) * 0.25;
        Vec3 fwd = Vec3.directionFromRotation(0, p.getYRot()), left = Vec3.directionFromRotation(0, p.getYRot() - 90);
        Vec3 push = fwd.scale(p.input.forwardImpulse).add(left.scale(p.input.leftImpulse));
        if (push.lengthSqr() > 1) push = push.normalize();
        v = drag(v, 0.93).add(push.scale((p.isSprinting() ? 0.075 : 0.045) * up));
        p.setDeltaMovement(v.x, vy, v.z);
        p.fallDistance = 0;
    }
}
