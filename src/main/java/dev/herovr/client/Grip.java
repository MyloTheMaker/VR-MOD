package dev.herovr.client;

import dev.herovr.HeroConfig;
import dev.herovr.ability.Abilities;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A hand's two fingers in VR: the trigger fires its first power, the grip its second.
 * With a web shooter on it's different: the trigger shoots, and the grip holds on. It holds the web you're on (so you can let go
 * of the trigger), the other hand's web (pull it towards you, hand over hand), or a wall. On a flat screen the web
 * shooters stick to walls too: jump against one and keep going to climb it, sneak to hang on.
 */
public final class Grip {
    private Grip() {}

    private static final class Hand {
        /** This press is ours: both fingers up ends it. */
        boolean armed;
        /** The grip holds on to things, instead of firing the second power. */
        boolean grabs;
        boolean trigger, grip, firing, again;
        /** What it's stuck to. */
        Vec3 wall;
        void letGo() { armed = trigger = grip = firing = again = false; wall = null; }
    }

    private static final Hand[] HANDS = {new Hand(), new Hand()};
    /** Bits from the bridge this tick, by side: 1 = trigger, 2 = grip. */
    private static final int[] RAW = new int[2];

    static boolean shooter(Player p, Side side) { return Loadout.of(p).gear(GearSlot.wrist(side)).is(ModContent.WEB_SHOOTER.get()); }

    static boolean grabs(Player p, Side side) { return HeroConfig.VR_GRIP.get() && shooter(p, side); }

    /** Only the grip is squeezed, as far as we can tell. */
    public static boolean only(Side side) { VRClient.buttons(RAW); return RAW[side.ordinal()] == 2; }

    /** A squeeze of a hand that has powers. True: this takes care of it, false: just fire. */
    static boolean press(LocalPlayer p, Side side) {
        VRClient.buttons(RAW);
        if (RAW[side.ordinal()] == 0) return false; // can't tell which finger it was
        HANDS[side.ordinal()].letGo();
        HANDS[side.ordinal()].armed = true;
        HANDS[side.ordinal()].grabs = grabs(p, side);
        return true;
    }

    /** Both fingers let go. */
    static void release(Side side) {
        Hand h = HANDS[side.ordinal()];
        PowerInput.vrRelease(side, false);
        PowerInput.vrRelease(side, true);
        unhand(side);
        h.armed = false;
        h.trigger = h.grip = h.firing = h.again = false;
    }

    static boolean armed(Side side) { return HANDS[side.ordinal()].armed; }
    public static boolean onWall() { return HANDS[0].wall != null || HANDS[1].wall != null; }

    static void clear() { for (Hand h : HANDS) h.letGo(); for (Swing.Line l : Swing.LINES) { l.held = false; l.helper = null; } flat = false; }

    /** Before the powers run. */
    static void tick(LocalPlayer p) {
        if (!HANDS[0].armed && !HANDS[1].armed) return;
        if (!VRClient.standing()) { for (Side s : Side.values()) if (armed(s)) release(s); return; }
        VRClient.buttons(RAW);
        for (Side side : Side.values()) {
            Hand h = HANDS[side.ordinal()];
            if (!h.armed) continue;
            if (h.grabs != grabs(p, side) || !Loadout.of(p).powers()) { release(side); continue; }
            boolean trigger = (RAW[side.ordinal()] & 1) != 0, grip = (RAW[side.ordinal()] & 2) != 0;
            if (!h.grabs) {
                if (trigger != h.trigger) { if (trigger) PowerInput.vrPress(side, false); else PowerInput.vrRelease(side, false); }
                if (grip != h.grip) { if (grip) PowerInput.vrPress(side, true); else PowerInput.vrRelease(side, true); }
                h.trigger = trigger;
                h.grip = grip;
                continue;
            }
            Swing.Line line = Swing.LINES[side.ordinal()];
            // trigger
            if (h.again) { h.again = false; if (trigger) { PowerInput.vrPress(side, false); h.firing = true; } }
            if (trigger && !h.trigger) {
                if (h.firing) { PowerInput.vrRelease(side, false); h.firing = false; h.again = true; } // the grip was holding the last one: a new web
                else { PowerInput.vrPress(side, false); h.firing = true; }
            }
            if (h.firing && !trigger && !(grip && line.on() && h.wall == null)) { PowerInput.vrRelease(side, false); h.firing = false; }
            // grip
            if (grip) hold(p, side, h, !h.grip); else if (h.grip) unhand(side);
            line.held = grip && line.on() && h.wall == null;
            h.trigger = trigger;
            h.grip = grip;
        }
    }

    private static void hold(LocalPlayer p, Side side, Hand h, boolean fresh) {
        Aim a = VRClient.hand(side);
        if (a == null || h.wall != null) return;
        float s = VRClient.worldScale();
        Swing.Line own = Swing.LINES[side.ordinal()], other = Swing.LINES[1 - side.ordinal()];
        if (!own.on() || fresh) {
            if (touches(p, a, s)) {
                h.wall = a.pos();
                PacketDistributor.sendToServer(new Net.Action(5));
                p.playSound(SoundEvents.SLIME_BLOCK_PLACE, 0.35f, 1.5f);
                VRClient.rumble(side, 0.08f, 0.9f);
                return;
            }
        }
        if (own.on() || !other.on() || other.helper != null) return;
        Aim from = VRClient.hand(side.opposite());
        if (from == null) return;
        // anywhere along the web within reach
        Vec3 line = other.pivotPoint().subtract(from.pos());
        double along = Math.clamp(a.pos().subtract(from.pos()).dot(line) / Math.max(1e-6, line.lengthSqr()), 0, 1);
        if (from.pos().add(line.scale(along)).distanceTo(a.pos()) > 0.24 * s) return;
        other.helper = side;
        p.playSound(SoundEvents.WOOL_STEP, 0.6f, 1.4f);
        VRClient.rumble(side, 0.08f, 0.8f);
    }

    private static boolean touches(LocalPlayer p, Aim a, float s) {
        double r = 0.12 * s;
        return !p.level().noBlockCollision(p, new AABB(a.pos(), a.pos()).inflate(r)) || !p.level().noBlockCollision(p, new AABB(a.pos(), a.pos()).move(a.dir().scale(-0.08 * s)).inflate(r * 0.8));
    }

    private static void unhand(Side side) {
        Hand h = HANDS[side.ordinal()];
        Swing.LINES[side.ordinal()].held = false;
        if (Swing.LINES[1 - side.ordinal()].helper == side) Swing.LINES[1 - side.ordinal()].helper = null;
        if (h.wall == null) return;
        h.wall = null;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || onWall()) return;
        // let go while pulling: you fly on
        Vec3 v = VRClient.handVelocity(side).scale(-1.5);
        if (v.length() > 1.3) v = v.normalize().scale(1.3);
        if (v.length() > 0.12) {
            p.setDeltaMovement(v.add(0, 0.12, 0));
            Flight.coast();
        }
    }

    /** After everything else that moves you: a hand on a wall stays where it is, so you move instead. */
    static void move(LocalPlayer p) {
        if (!VRClient.active()) { flat(p); return; }
        flat = false;
        Vec3 v = Vec3.ZERO;
        int n = 0;
        for (Side side : Side.values()) {
            Hand h = HANDS[side.ordinal()];
            if (h.wall == null) continue;
            Aim a = VRClient.hand(side);
            if (a == null || a.pos().distanceTo(h.wall) > 1.4 * VRClient.worldScale()) { h.wall = null; continue; } // torn off
            v = v.add(h.wall.subtract(a.pos()));
            n++;
        }
        if (n == 0) return;
        v = v.scale(1.0 / n);
        p.setDeltaMovement(v.length() > 0.9 ? v.normalize().scale(0.9) : v);
        p.fallDistance = 0;
        if (p.tickCount % 10 == 0) PacketDistributor.sendToServer(new Net.Action(5));
    }

    // ---------------------------------------------------------------- flat screen

    private static boolean flat;

    private static boolean wallBeside(Player p) { return !p.level().noBlockCollision(p, p.getBoundingBox().deflate(0, 0.1, 0).inflate(0.07, 0, 0.07)); }

    private static void flat(LocalPlayer p) {
        flat = false;
        Loadout l = Loadout.of(p);
        if (p.onGround() || p.isInWater() || p.isPassenger() || p.isSpectator() || p.getAbilities().flying || p.onClimbable() || Swing.swinging() || Swing.zipping() || Flight.flying()
            || !l.powers() || !shooter(p, Side.LEFT) && !shooter(p, Side.RIGHT) || !wallBeside(p)) return;
        Vec3 v = p.getDeltaMovement();
        boolean up = p.input.jumping && p.horizontalCollision && v.y < 0.2, hang = p.isShiftKeyDown() && v.y < 0.25;
        if (!up && !hang) return;
        flat = true;
        // hanging on you can still shuffle sideways
        p.setDeltaMovement(up ? v.x : v.x * 0.6, up ? 0.21 : 0, up ? v.z : v.z * 0.6);
        p.fallDistance = 0;
        if (p.tickCount % 10 == 0) PacketDistributor.sendToServer(new Net.Action(5));
        if (up && p.tickCount % 6 == 0) p.playSound(SoundEvents.SLIME_BLOCK_STEP, 0.25f, 1.6f);
    }

    /** Is this player on a wall? (For the pose; other people's is a good guess from how they move.) */
    public static boolean clinging(Player p) {
        if (p == Minecraft.getInstance().player) return flat;
        if (p.onGround() || p.isInWater() || p.getAbilities().flying || VR.isVR(p) || !shooter(p, Side.LEFT) && !shooter(p, Side.RIGHT)) return false;
        Loadout l = Loadout.of(p);
        double dy = p.getY() - p.yo;
        return dy > -0.02 && dy < 0.3 && !l.isOn(Abilities.LEVITATE) && !l.isOn(Abilities.COMET_FLIGHT) && !l.isOn(Abilities.JET_FLIGHT) && !l.isOn(Abilities.HOVERBOARD) && !l.isOn(Abilities.HELPER_ARMS) && wallBeside(p) && (dy > 0.1 || p.isCrouching());
    }
}
