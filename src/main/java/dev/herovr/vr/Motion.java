package dev.herovr.vr;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * What your hand really has to do in VR for a power: hold its button and make the move. A new power gets one with a line
 * in the list below; without one its button is enough. On a flat screen none of this matters.
 */
public enum Motion {
    /** Out, the way you point. */ PUNCH(false),
    /** Forwards from the shoulder or the wrist, like a ball. */ THROW(false),
    /** Down hard. */ SLAM(true),
    /** Up. */ RAISE(true),
    /** Towards you. */ PULL(true),
    /** Across, either way. */ SWEEP(true),
    /** To your mouth, and there it stays: see {@link #atMouth}. */ MOUTH(true);

    /** Blocks a tick your hand has to go for it: 0.085 is 1.7 metres a second, a brisk move but no workout. */
    public static final double SPEED = 0.085;

    /** Whether it goes where you pointed before the move, since the move itself points somewhere else. */
    public final boolean before;

    Motion(boolean before) { this.before = before; }

    /** v: your hand's speed at your own size; hand: where it points; head: where you look. */
    public boolean made(Vec3 v, Vec3 hand, Vec3 head) {
        double speed = v.length();
        if (speed < SPEED) return false;
        Vec3 way = v.scale(1 / speed), flat = new Vec3(head.x, 0, head.z);
        Vec3 f = flat.lengthSqr() < 1e-4 ? new Vec3(hand.x, 0, hand.z).normalize() : flat.normalize(), r = new Vec3(-f.z, 0, f.x);
        return switch (this) {
            case PUNCH -> way.dot(hand) > 0.6 || way.dot(f) > 0.7;
            case THROW -> way.dot(f) > 0.35 || way.dot(hand) > 0.7;
            case SLAM -> way.y < -0.7;
            case RAISE -> way.y > 0.7;
            case PULL -> way.dot(f) < -0.5 || way.dot(hand) < -0.6;
            case SWEEP -> Math.abs(way.dot(r)) > 0.65;
            case MOUTH -> false;
        };
    }

    /** Is this hand at your mouth, as if you held a horn? */
    public static boolean atMouth(Vec3 head, Vec3 look, Vec3 hand, double scale) {
        return hand.distanceTo(head.add(look.scale(0.12 * scale)).add(0, -0.12 * scale, 0)) < 0.2 * scale;
    }

    /** Is this arm held out straight, as if to call something to it? Everything at your own size; the head is only there to find the shoulder. */
    public static boolean reaching(Vec3 head, Vec3 look, Vec3 hand, Vec3 points, dev.herovr.gear.Side side, double scale) {
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) return false;
        Vec3 f = flat.normalize(), r = new Vec3(-f.z, 0, f.x);
        Vec3 shoulder = head.add(0, -0.24 * scale, 0).add(r.scale((side == dev.herovr.gear.Side.RIGHT ? 0.17 : -0.17) * scale)), arm = hand.subtract(shoulder).scale(1 / scale);
        double far = arm.length();
        return far > 0.46 && Math.abs(arm.y) / far < 0.5 && points.dot(arm.scale(1 / far)) > 0.6;
    }

    public Component label() { return Component.translatable("motion.herovr." + name().toLowerCase(java.util.Locale.ROOT)); }

    private static final Map<Ability, Motion> ALL = new HashMap<>();
    private static void are(Motion m, Ability... all) { for (Ability a : all) ALL.put(a, m); }

    /** Null: the button is enough. */
    public static Motion of(Ability a) { return ALL.get(a); }
    public static Map<Ability, Motion> all() { return java.util.Collections.unmodifiableMap(ALL); }

    static {
        are(PUNCH, Abilities.DAZZLE, Abilities.RAVEN_HARRY, Abilities.FORCE_PUSH, Abilities.LONG_PUNCH, Abilities.LIGHT_FIST, Abilities.SHIELD_CHARGE, Abilities.SONIC_DASH, Abilities.VOLT_DASH, Abilities.PHASE_STRIKE,
            Abilities.MIND_BLAST, Abilities.PHOTON_LANCE, Abilities.SCRAP_SHOT, Abilities.TENDRILS, Abilities.INFECT, Abilities.DISCHARGE, Abilities.BOLT_RIDE, Abilities.DREAD, Abilities.MIRAGE_MORPH, Abilities.DREAM_FRIGHT);
        are(MOUTH, Abilities.HORN_CALL);
        are(THROW, Abilities.BOUNCE_FIRE, Abilities.SPIN_DISC, Abilities.CAP_TOSS, Abilities.BONE_THROW, Abilities.NINE_RINGS, Abilities.HAMMER_THROW, Abilities.MOON_DISC, Abilities.SMOKE_BOMB, Abilities.THROWING_STARS, Abilities.STICKY_BOMB, Abilities.ACID_SPIT, Abilities.VENOM_SPIT, Abilities.DEPTH_CHARGE, Abilities.FLASHBANG, Abilities.HARPOON,
            Abilities.BUBBLE_TRAP, Abilities.STAR_SHOT, Abilities.CHAIN_LIGHTNING, Abilities.GRAVITY_WELL, Abilities.GRAB_TOSS, Abilities.WEB_TRAP);
        are(SLAM, Abilities.GRAVE_GRIP, Abilities.GRAVITY_CRUSH, Abilities.HAMMER_ARMS, Abilities.LIGHT_HAMMER, Abilities.TITAN_SLAM, Abilities.GROUND_POUND, Abilities.SKY_STRIKE, Abilities.ARROW_RAIN, Abilities.AIRSTRIKE, Abilities.STARFALL,
            Abilities.FISSURE, Abilities.EMP_PULSE, Abilities.HEAL_FIELD, Abilities.FROST_BURST, Abilities.BASS_DROP, Abilities.ECHO_FIELD, Abilities.FORGE_SHATTER, Abilities.STAFF_SLAM, Abilities.AXE_STRIKE, Abilities.HAMMER_STRIKE);
        are(RAISE, Abilities.WHIRL_UP, Abilities.PRIZE_BOX, Abilities.RAISE_DEAD, Abilities.REVEAL, Abilities.BIFROST, Abilities.GEYSER, Abilities.ERUPTION, Abilities.ROCK_BREAKER, Abilities.CRYSTAL_SPIKES, Abilities.CRYSTAL_PRISON, Abilities.THORN_WALL, Abilities.VINE_SNARE, Abilities.LIGHT_BRIDGE, Abilities.UPDRAFT,
            Abilities.ROCKET_LEAP, Abilities.KICKFLIP, Abilities.MAGNET_STORM, Abilities.BATTLE_CRY, Abilities.CALL_SPAWN, Abilities.FLAME_NOVA, Abilities.SUPERNOVA, Abilities.HEALING_LIGHT, Abilities.TEMPEST, Abilities.CLEANSE,
            Abilities.SPIKE_BURST, Abilities.RELEASE_SHADOWS, Abilities.TETHER_ORBIT, Abilities.BLOOM_BURST, Abilities.NOVA_HALO, Abilities.HALLOW, Abilities.GODS_MIGHT);
        are(PULL, Abilities.RING_BIND, Abilities.METAL_PULL, Abilities.WHIP_GRAB, Abilities.PURGE, Abilities.MIND_CONTROL, Abilities.DEVOUR, Abilities.SHADOW_BIND, Abilities.POUNCE, Abilities.TETHER_STEP, Abilities.MIRAGE_SWAP);
        are(SWEEP, Abilities.TIDAL_WAVE, Abilities.CLAW_SLASH, Abilities.WHIP_CRACK, Abilities.CLOAK_SWEEP, Abilities.BLADE_ARMS, Abilities.EMBER_FEATHERS, Abilities.TOXIC_CLOUD, Abilities.LEG_FLURRY, Abilities.QUICK_DODGE,
            Abilities.SANDSTORM, Abilities.REWIND, Abilities.STOP_CLOCK, Abilities.ECHO_STRIKE, Abilities.DREAM_SLEEP);
    }
}
