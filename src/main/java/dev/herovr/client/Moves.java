package dev.herovr.client;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;

/** How the gear sets move you: dashes, leaps, gliding, flying, swimming and running on water. */
public final class Moves {
    private Moves() {}

    private static int air, flapWait;
    private static boolean wasJumping;

    private static Vec3 look(LocalPlayer p) {
        Aim head = VRClient.head();
        return head != null ? head.dir() : p.getLookAngle();
    }

    /** Volt Dash: along the hand in VR, else where you look. Never into the ground. */
    static void dash(LocalPlayer p, Side side) {
        Aim hand = VRClient.standing() ? VRClient.hand(side) : null;
        Vec3 d = hand != null ? hand.dir() : look(p);
        if (p.onGround()) d = new Vec3(d.x, Math.max(0.12, d.y), d.z).normalize();
        p.setDeltaMovement(d.scale(2.1));
        Flight.coast();
    }

    static void charge(LocalPlayer p) {
        if (Loadout.of(p).isOn(Abilities.SHIELD_THROW)) return; // it isn't here
        Vec3 d = look(p);
        d = new Vec3(d.x, 0, d.z);
        if (d.lengthSqr() < 1e-4) return;
        p.setDeltaMovement(d.normalize().scale(1.7).add(0, 0.12, 0));
        Flight.coast();
    }

    static void pounce(LocalPlayer p) {
        Vec3 d = look(p);
        p.setDeltaMovement(d.x * 1.6, Math.max(0.26, d.y * 1.3 + 0.2), d.z * 1.6);
        Flight.coast();
    }

    /** Let go of the rubber band. */
    static void sling(LocalPlayer p, float charge) {
        Vec3 d = look(p);
        if (p.onGround()) d = new Vec3(d.x, Math.max(0.2, d.y), d.z).normalize();
        p.setDeltaMovement(d.scale((0.8 + 1.9 * charge) * Math.max(dev.herovr.gear.Upgrades.speed(p, Abilities.SLINGSHOT), dev.herovr.gear.Upgrades.speed(p, Abilities.SLINGSHOT, Side.LEFT))).add(0, 0.15, 0));
        Flight.coast();
        VRClient.rumble(Side.LEFT, 0.2f, 0.9f);
        VRClient.rumble(Side.RIGHT, 0.2f, 0.9f);
    }

    static void pound(LocalPlayer p) { if (!p.onGround()) p.setDeltaMovement(0, -2.6, 0); }

    /** The way you're walking, or back if you aren't. */
    static void dodge(LocalPlayer p) {
        Vec3 d = look(p), f = new Vec3(d.x, 0, d.z);
        if (f.lengthSqr() < 1e-4) return;
        f = f.normalize();
        Vec3 go = f.scale(p.input.forwardImpulse).add(new Vec3(f.z, 0, -f.x).scale(p.input.leftImpulse));
        go = go.lengthSqr() < 0.01 ? f.scale(-1) : go.normalize();
        p.setDeltaMovement(go.scale(1.25).add(0, 0.18, 0));
    }

    static void leap(LocalPlayer p) {
        Vec3 d = look(p), flat = new Vec3(d.x, 0, d.z);
        if (flat.lengthSqr() > 1e-4) flat = flat.normalize();
        p.setDeltaMovement(p.getDeltaMovement().multiply(0.5, 0, 0.5).add(flat.scale(0.75 + 0.35 * Math.max(0, 1 - Math.abs(d.y)))).add(0, 1.05 + 0.45 * Math.max(0, d.y), 0));
        Flight.coast();
        VRClient.rumble(Side.LEFT, 0.3f, 0.8f);
        VRClient.rumble(Side.RIGHT, 0.3f, 0.8f);
    }

    /** Afterburner: that way, hard, on top of what you had. */
    static void burn(LocalPlayer p) {
        Vec3 d = look(p);
        if (p.onGround()) d = new Vec3(d.x, Math.max(0.25, d.y), d.z).normalize();
        Vec3 v = p.getDeltaMovement(), on = d.scale(Math.max(0, v.dot(d))).add(d.scale(1.7));
        p.setDeltaMovement(on.length() > 3 ? on.normalize().scale(3) : on);
        Flight.coast();
        VRClient.rumble(Side.LEFT, 0.3f, 0.9f);
        VRClient.rumble(Side.RIGHT, 0.3f, 0.9f);
    }

    /** The Pinwheel Cap. */
    static void whirl(LocalPlayer p) {
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 1.25, v.z);
    }

    // ---- Jump Chain
    private static int chain, landed = 99, wall = 99;
    private static boolean ground = true;
    private static Vec3 off = Vec3.ZERO;

    /** The second jump right after landing goes higher, the third much higher. Against a wall you slide, and jump kicks you off it. */
    private static void jumps(LocalPlayer p, Loadout l, boolean flap) {
        boolean was = ground, busy = p.isInWater() || p.isInLava() || p.isPassenger() || p.getAbilities().flying || p.isFallFlying() || p.onClimbable() || Swing.swinging();
        ground = p.onGround();
        landed = ground ? was ? landed + 1 : 0 : landed;
        wall++;
        if (busy) { chain = 0; return; }
        Vec3 v = p.getDeltaMovement();
        if (was && !ground && v.y > 0.2 && p.input.jumping) {
            chain = landed < 8 && chain < 3 && v.horizontalDistance() > 0.08 ? chain + 1 : 1;
            double more = dev.herovr.gear.Upgrades.speed(p, Abilities.JUMP_CHAIN);
            if (chain == 2) p.setDeltaMovement(v.x, 0.52 * more, v.z);
            if (chain == 3) p.setDeltaMovement(v.x * 1.15, 0.86 * more, v.z * 1.15);
            if (chain > 1) puff(p, chain == 3 ? 12 : 5, chain == 3 ? 1.5f : 1.2f);
            return;
        }
        if (ground || l.provides(Abilities.WEB_SWING, Side.LEFT) || l.provides(Abilities.WEB_SWING, Side.RIGHT)) return; // webs have their own way with walls
        if (p.horizontalCollision) {
            Vec3 n = Vec3.ZERO;
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) if (!p.level().noCollision(p, p.getBoundingBox().move(d.getStepX() * 0.08, 0, d.getStepZ() * 0.08))) n = n.subtract(d.getStepX(), 0, d.getStepZ());
            if (n.lengthSqr() > 0.1) { off = n.normalize(); wall = 0; }
            if (n.lengthSqr() > 0.1 && v.y < -0.13 && !p.isShiftKeyDown()) {
                p.setDeltaMovement(v.x, -0.13, v.z);
                p.fallDistance = 0;
                if (p.tickCount % 3 == 0) p.level().addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, p.getX() - off.x * 0.3, p.getY() + 0.2, p.getZ() - off.z * 0.3, 0, 0.02, 0);
            }
        }
        if (flap && wall < 5) {
            wall = 99;
            chain = 1;
            p.setDeltaMovement(off.x * 0.42 + v.x * 0.3, 0.62, off.z * 0.42 + v.z * 0.3);
            puff(p, 6, 1.4f);
        }
    }

    private static void puff(LocalPlayer p, int n, float pitch) {
        for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n; p.level().addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), Math.cos(a) * 0.12, 0.02, Math.sin(a) * 0.12); }
        p.playSound(SoundEvents.SLIME_BLOCK_FALL, 0.6f, pitch);
        VRClient.rumble(Side.LEFT, 0.08f, 0.5f);
        VRClient.rumble(Side.RIGHT, 0.08f, 0.5f);
    }

    static void updraft(LocalPlayer p) {
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, Math.max(v.y, 0) * 0.5 + 1.55, v.z);
        Flight.coast();
    }

    /** Jet pack: jump goes up, walking keys push, sneak hovers, and otherwise you sink gently on low flames. */
    private static void jets(LocalPlayer p) {
        boolean up = dev.herovr.gear.Upgrades.wears(p, dev.herovr.gear.ModContent.JET_PACK.get());
        Vec3 v = p.getDeltaMovement(), d = look(p);
        double vy = Flight.undoGravity(p, v.y);
        Vec3 flat = new Vec3(d.x, 0, d.z), push = Vec3.ZERO;
        if (flat.lengthSqr() > 1e-4) {
            flat = flat.normalize();
            push = flat.scale(p.input.forwardImpulse).add(new Vec3(flat.z, 0, -flat.x).scale(p.input.leftImpulse));
            if (push.length() > 1) push = push.normalize();
            push = push.scale((p.isSprinting() ? 0.062 : 0.042) * (up ? 1.2 : 1) * dev.herovr.gear.Upgrades.speed(p, Abilities.JET_FLIGHT));
        }
        double want = p.input.jumping ? (up ? 0.86 : 0.72) * dev.herovr.gear.Upgrades.speed(p, Abilities.JET_FLIGHT) : p.input.shiftKeyDown ? 0 : -0.16;
        vy += Math.clamp(want - vy, -0.09, 0.12 * dev.herovr.gear.Upgrades.speed(p, Abilities.JET_FLIGHT));
        p.setDeltaMovement(v.x / Flight.AIR * 0.955 + push.x, vy, v.z / Flight.AIR * 0.955 + push.z);
        p.fallDistance = 0;
        if (p.input.jumping && p.tickCount % 3 == 0) { VRClient.rumble(Side.LEFT, 0.04f, 0.15f); VRClient.rumble(Side.RIGHT, 0.04f, 0.15f); }
    }

    private static int hop;

    static void kickflip(LocalPlayer p) {
        Vec3 d = look(p), v = p.getDeltaMovement(), f = new Vec3(d.x, 0, d.z);
        if (f.lengthSqr() > 1e-4) f = f.normalize();
        p.setDeltaMovement(v.x + f.x * 0.45, 0.72, v.z + f.z * 0.45);
        hop = 14;
        Flight.coast();
    }

    /** How high the floor (or water) is there, seen from the board. Too high to ride onto counts as nothing. */
    private static double floor(LocalPlayer p, Vec3 at) {
        var hit = p.level().clip(new net.minecraft.world.level.ClipContext(at.add(0, 1.2, 0), at.add(0, -3, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, p));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().y > at.y + 1.15 ? -1e6 : hit.getLocation().y;
    }

    /** Hovers a bit over ground and water, up steps too. Walking keys push, jump hops, sneak brakes. */
    private static void board(LocalPlayer p, boolean jump) {
        Vec3 v = p.getDeltaMovement(), d = look(p), flat = new Vec3(d.x, 0, d.z), push = Vec3.ZERO;
        if (flat.lengthSqr() > 1e-4) {
            flat = flat.normalize();
            push = flat.scale(p.input.forwardImpulse).add(new Vec3(flat.z, 0, -flat.x).scale(p.input.leftImpulse * 0.5));
            if (push.length() > 1) push = push.normalize();
            push = push.scale((p.isSprinting() ? 0.055 : 0.038) * (dev.herovr.gear.Upgrades.wears(p, dev.herovr.gear.ModContent.HOVERBOARD.get()) ? 1.2 : 1) * dev.herovr.gear.Upgrades.speed(p, Abilities.HOVERBOARD));
        }
        double keep = p.input.shiftKeyDown ? 0.86 : 0.957, friction = p.onGround() ? 1 : Flight.AIR, speed = Math.hypot(v.x, v.z), vy = v.y;
        double floor = floor(p, p.position());
        if (speed > 0.05) floor = Math.max(floor, floor(p, p.position().add(v.x / speed * (0.5 + speed), 0, v.z / speed * (0.5 + speed))));
        double gap = p.getY() - floor;
        if (hop > 0) { hop--; if (vy < 0 && gap < 0.7) hop = 0; }
        else if (jump && gap < 1.3) { vy = 0.62; hop = 9; p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.4f, 1.8f); }
        else if (p.isInWater()) vy = 0.3;
        else if (gap < 1.9) vy = Math.clamp((0.55 + 0.05 * Math.sin(p.tickCount * 0.12) - gap) * 0.35, -0.28, 0.42);
        else vy = Math.max(vy, -0.75);
        p.setDeltaMovement(v.x / friction * keep + push.x, vy, v.z / friction * keep + push.z);
        p.fallDistance = 0;
        if (speed > 0.5 && p.tickCount % 4 == 0) { VRClient.rumble(Side.LEFT, 0.03f, 0.08f); VRClient.rumble(Side.RIGHT, 0.03f, 0.08f); }
    }

    /** Straight where you look, fast. */
    static void boost(LocalPlayer p, double speed) {
        p.setDeltaMovement(look(p).normalize().scale(speed).add(0, p.onGround() ? 0.25 : 0.08, 0));
        Flight.coast();
    }

    /** Helper arms carry you up whatever you walk into. */
    private static boolean armClimb(LocalPlayer p) {
        if (!p.horizontalCollision || p.input.forwardImpulse < 0.1 || p.isInWater() || p.getAbilities().flying || p.isPassenger()) return false;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, p.input.shiftKeyDown ? 0 : 0.27, v.z);
        p.fallDistance = 0;
        if (p.tickCount % 7 == 0) p.playSound(SoundEvents.IRON_GOLEM_STEP, 0.35f, 1.5f);
        return true;
    }

    /** The water jet pushes back; pointed down it holds you up. */
    static void jet(LocalPlayer p, Side side) {
        Aim hand = VRClient.standing() ? VRClient.hand(side) : null;
        Vec3 dir = hand != null ? hand.dir() : p.getLookAngle();
        double down = Math.max(0, -dir.y);
        Vec3 push = dir.scale(-(0.02 + 0.115 * down * down));
        Vec3 v = p.getDeltaMovement().add(push);
        if (p.onGround() && push.y > 0.06) v = v.add(0, 0.1, 0);
        if (v.length() > 1.2 && v.length() > p.getDeltaMovement().length()) return;
        p.setDeltaMovement(v);
        if (down > 0.4) p.fallDistance = 0;
        VRClient.rumble(side, 0.05f, 0.25f);
    }

    /** Every tick. True: one of these is flying you, so nothing else should. */
    static boolean tick(LocalPlayer p, boolean free) {
        Loadout l = Loadout.of(p);
        boolean flap = p.input.jumping && !wasJumping;
        wasJumping = p.input.jumping;
        if (l.isOn(Abilities.JUMP_CHAIN)) jumps(p, l, flap); else { chain = 0; ground = p.onGround(); }
        air = free ? air + 1 : 0;
        if (flapWait > 0) flapWait--;
        if (l.isOn(Abilities.TORRENT) && p.isInWater() && !p.getAbilities().flying && !p.isPassenger()) swim(p);
        if (l.isOn(Abilities.SUPER_SPEED)) onWater(p);
        if (l.isOn(Abilities.HELPER_ARMS) && !Swing.swinging() && armClimb(p)) return true;
        if (l.isOn(Abilities.HOVERBOARD) && !Swing.swinging() && !p.isInLava() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()) { board(p, flap); return true; }
        if (!free || Swing.swinging()) return false;
        if (l.isOn(Abilities.JET_FLIGHT)) { jets(p); return true; }
        if (l.isOn(Abilities.COMET_FLIGHT)) { comet(p); return true; }
        if (l.isOn(Abilities.BLAZE_GLIDE)) return glide(p, flap);
        return false;
    }

    /** Goes where you look; without going forward you hang in the air. */
    private static void comet(LocalPlayer p) {
        Vec3 v = p.getDeltaMovement(), d = look(p);
        v = new Vec3(v.x / Flight.AIR, Flight.undoGravity(p, v.y), v.z / Flight.AIR);
        Vec3 left = new Vec3(d.z, 0, -d.x);
        Vec3 want = Vec3.ZERO;
        if (p.input.forwardImpulse > 0.1) want = d.scale((p.isSprinting() ? 1.55 : 0.85) * Math.min(1, p.input.forwardImpulse));
        else if (p.input.forwardImpulse < -0.1) want = d.scale(-0.35);
        if (Math.abs(p.input.leftImpulse) > 0.1 && left.lengthSqr() > 1e-4) want = want.add(left.normalize().scale(0.4 * p.input.leftImpulse));
        if (p.input.jumping) want = want.add(0, 0.5, 0);
        if (p.input.shiftKeyDown) want = want.add(0, -0.5, 0);
        want = want.scale(dev.herovr.gear.Upgrades.speed(p, Abilities.COMET_FLIGHT));
        p.setDeltaMovement(v.lerp(want, want.lengthSqr() > v.lengthSqr() ? 0.09 : 0.13));
        p.fallDistance = 0;
    }

    /** Dive for speed, pull up to trade it for height, jump to flap. */
    private static boolean glide(LocalPlayer p, boolean flap) {
        Vec3 v = p.getDeltaMovement(), d = look(p);
        if (air < 6 && v.y > 0) return false; // an ordinary jump first
        double vy = Flight.undoGravity(p, v.y);
        Vec3 flat = new Vec3(d.x, 0, d.z);
        flat = flat.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
        double s = Math.sqrt(v.x * v.x + v.z * v.z) / Flight.AIR;
        double up = dev.herovr.gear.Upgrades.speed(p, Abilities.BLAZE_GLIDE);
        s = Math.clamp(s + (d.y < 0 ? -d.y * 0.05 * up : -d.y * 0.035) - 0.004, 0.3, 1.7 * up);
        double want = d.y > 0 ? d.y * s * 0.8 - 0.09 : d.y * 0.9 - 0.09;
        vy += (want - vy) * 0.18;
        if (flap && flapWait == 0) {
            flapWait = 14;
            vy = Math.max(vy, 0) + 0.62;
            s = Math.min(1.7 * up, s + 0.15 * up);
            p.playSound(SoundEvents.PHANTOM_FLAP, 0.8f, 1.1f);
            dev.herovr.client.anim.Anims.flap(p);
            VRClient.rumble(Side.LEFT, 0.12f, 0.6f);
            VRClient.rumble(Side.RIGHT, 0.12f, 0.6f);
        }
        if (p.input.shiftKeyDown) { s *= 0.94; vy -= 0.03; }
        Vec3 way = new Vec3(v.x / Flight.AIR, 0, v.z / Flight.AIR).lerp(flat.scale(s), 0.2);
        p.setDeltaMovement(way.x, vy, way.z);
        p.fallDistance = 0;
        return true;
    }

    private static void swim(LocalPlayer p) {
        if (p.input.forwardImpulse < 0.1) return;
        Vec3 v = p.getDeltaMovement().lerp(look(p).scale((p.isUnderWater() ? 1.15 : 1.0) * dev.herovr.gear.Upgrades.speed(p, Abilities.TORRENT)), 0.22);
        p.setDeltaMovement(v);
        // shooting out of the water keeps its speed
        if (v.y > 0.35) Flight.coast();
    }

    private static void onWater(LocalPlayer p) {
        if (p.isShiftKeyDown() || p.isUnderWater() || p.isPassenger() || p.getAbilities().flying) return;
        Vec3 v = p.getDeltaMovement();
        if (v.horizontalDistance() < 0.17 || v.y > 0.1) return;
        BlockPos in = BlockPos.containing(p.getX(), p.getY() - 0.12, p.getZ());
        var fluid = p.level().getFluidState(in);
        if (!fluid.is(FluidTags.WATER) || !p.level().getFluidState(in.above()).isEmpty()) return;
        double top = in.getY() + fluid.getHeight(p.level(), in) + 0.02;
        if (p.getY() < top - 0.75) return;
        p.setDeltaMovement(v.x, Math.clamp(top - p.getY(), -0.1, 0.35), v.z);
        p.setOnGround(true); // runs, and can jump
        p.fallDistance = 0;
    }

    static ClientAbility instant(java.util.function.BiConsumer<LocalPlayer, Side> move) {
        return new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) {
                Vec3 before = p.getDeltaMovement();
                move.accept(p, side);
                double k = dev.herovr.gear.Upgrades.speed(p, a, side); // an upgraded one takes you further
                if (k != 1 && a != Abilities.GROUND_POUND) p.setDeltaMovement(before.add(p.getDeltaMovement().subtract(before).scale(k)));
                ClientAbility.super.press(p, side, a);
            }
        };
    }
}
