package dev.herovr.client.anim;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.BodyMotion;
import dev.herovr.client.magic.Drawing;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.VR;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * Every ability's animation, for everyone who isn't in VR. HOLD abilities have a "hold" (raising, then looping while the
 * button is down) and an "act" when it's let go; TAP and TOGGLE ones just an "act". Third person goes on the player
 * model (yours and other people's), first person on the arms FirstPersonArms draws.
 */
public final class Anims {
    private Anims() {}

    public record Set(Clip hold, Clip act) {}

    private static final Map<Ability, Set> ALL = new HashMap<>();

    public static void register(Ability a, Clip hold, Clip act) { ALL.put(a, new Set(hold, act)); }

    /** For abilities that didn't bring their own: raise the arm, push. */
    private static final Set DEFAULT = new Set(
        Clip.start().key(4).arm(-90, 0, 0).fp(-0.1f, 0.16f, -0.2f, 0, 0, 0).aims(),
        Clip.start().key(2).arm(-95, 0, 0).fp(-0.12f, 0.16f, -0.35f, 0, 0, 0).key(5).arm(-80, 0, 0).fp(-0.05f, 0.1f, 0.1f, 8, 0, 0).key(10).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());

    static {
        // ---- webs
        register(Abilities.WEB_SWING,
            // flick the web out, then hang from it
            Clip.start().key(2).arm(-70, -10, 0).fp(0.05f, -0.05f, 0.15f, 10, 0, 0).key(4).arm(-140, 0, 0).fp(-0.12f, 0.2f, -0.42f, -12, 0, 10)
                .key(7).arm(-172, 0, 0).other(-15, 0, 25).fp(-0.08f, 0.34f, -0.24f, 12, 0, 6).fpOther(0.08f, -0.1f, 0.05f, 0, 0, -8)
                .key(17).fp(-0.07f, 0.31f, -0.22f, 10, 0, 7).fpOther(0.1f, -0.08f, 0.04f, 0, 0, -10).key(27).fp(-0.08f, 0.34f, -0.24f, 12, 0, 6).fpOther(0.08f, -0.1f, 0.05f, 0, 0, -8).loop(7),
            // fling: both arms sweep back, legs trail
            Clip.start().arm(-172, 0, 0).other(-15, 0, 25).fp(-0.08f, 0.34f, -0.24f, 12, 0, 6).key(4).arm(-60, 0, 30).other(-60, 0, 30).legs(20, -10).fp(0.1f, 0.1f, -0.2f, 0, 0, -10).fpOther(0.1f, 0.1f, -0.2f, 0, 0, -10)
                .key(9).arm(45, 0, 28).other(45, 0, 28).legs(28, 18).fp(0.22f, -0.22f, 0.15f, -10, 0, -20).fpOther(0.22f, -0.22f, 0.15f, -10, 0, -20)
                .key(18).arm(38, 0, 24).other(38, 0, 24).key(24).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.WEB_ZIP, null,
            // throw it out, haul in with both hands, dive
            Clip.start().key(2).arm(-95, 0, 0).other(-70, 0, 0).fp(-0.12f, 0.2f, -0.4f, -8, 0, 0).fpOther(-0.1f, 0.1f, -0.25f, 0, 0, 0)
                .key(6).arm(-40, -25, 0).other(-40, -25, 0).legs(25, 10).fp(-0.05f, -0.05f, 0.3f, 18, 0, 0).fpOther(-0.05f, -0.05f, 0.3f, 18, 0, 0)
                .key(10).arm(-160, 0, 0).other(-160, 0, 0).legs(30, 20).fp(-0.15f, 0.2f, -0.3f, 0, 0, 0).fpOther(-0.15f, 0.2f, -0.3f, 0, 0, 0)
                .key(16).key(22).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.WEB_SHOT, null,
            Clip.start().key(1.5f).arm(-60, -5, 0).fp(0.02f, 0.02f, 0.14f, 8, 0, 0).key(3).arm(-94, 0, 0).fp(-0.14f, 0.2f, -0.42f, -10, 0, 8)
                .key(5).arm(-106, 0, 0).fp(-0.1f, 0.24f, -0.2f, 10, 0, 4).key(10).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.WEB_YANK, null,
            // out, then hand over hand back
            Clip.start().key(2.5f).arm(-95, 0, 0).other(-60, -20, 0).fp(-0.12f, 0.18f, -0.42f, -8, 0, 0).fpOther(-0.15f, 0.08f, -0.2f, 0, 0, 0)
                .key(5).key(9).arm(-15, 15, 12).other(-95, -30, 0).fp(0.12f, -0.1f, 0.38f, 20, -12, 0).fpOther(-0.22f, 0.16f, -0.35f, 0, 10, 0)
                .key(13).other(-20, 0, 8).fpOther(0.05f, -0.05f, 0.25f, 14, 0, 0).key(18).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        // ---- repulsors
        register(Abilities.REPULSOR_BLAST,
            // aim, the other hand braces it, and it shakes as it charges
            Clip.start().key(4).arm(-90, 0, 0).other(-75, -38, 0).fp(-0.16f, 0.2f, -0.18f, -4, 0, 0).fpOther(-0.3f, 0.06f, -0.05f, 0, 14, 0)
                .key(5).arm(-89, 1, 0).fp(-0.155f, 0.207f, -0.175f, -3, 0, 1).key(6).arm(-91, -1, 0).fp(-0.165f, 0.195f, -0.18f, -4.5f, 0, -1).key(7).arm(-90, 0, 0).fp(-0.16f, 0.2f, -0.18f, -4, 0, 0).loop(4).aims(),
            Clip.start().arm(-90, 0, 0).other(-75, -38, 0).fp(-0.16f, 0.2f, -0.18f, -4, 0, 0).fpOther(-0.3f, 0.06f, -0.05f, 0, 14, 0)
                .key(1.5f).arm(-128, 0, 6).other(-60, -20, 0).fp(-0.05f, 0.34f, 0.3f, 32, 0, 0).fpOther(-0.1f, 0, 0.1f, 6, 6, 0)
                .key(5).arm(-105, 0, 0).fp(-0.1f, 0.24f, 0.05f, 10, 0, 0).key(12).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.REPULSOR_THRUST,
            Clip.start().key(4).arm(16, 0, 24).other(10, 0, 18).legs(8, 4).fp(0.16f, -0.16f, -0.05f, -26, 0, -16).fpOther(0.12f, -0.12f, 0, -14, 0, -10)
                .key(6).arm(18, 0, 26).legs(10, 2).fp(0.165f, -0.152f, -0.05f, -25, 0, -17).key(8).arm(16, 0, 24).legs(8, 4).fp(0.16f, -0.16f, -0.05f, -26, 0, -16).loop(4),
            Clip.start().arm(16, 0, 24).other(10, 0, 18).legs(8, 4).fp(0.16f, -0.16f, -0.05f, -26, 0, -16).key(8).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- shield: guard across the body, then wind up and sling it
        register(Abilities.SHIELD_THROW,
            Clip.start().key(4).arm(-72, -32, 0).fp(-0.42f, 0.1f, -0.12f, 0, 24, 0).key(16).fp(-0.42f, 0.112f, -0.12f, 1, 24, 0).key(28).fp(-0.42f, 0.1f, -0.12f, 0, 24, 0).loop(4),
            Clip.start().arm(-72, -32, 0).fp(-0.42f, 0.1f, -0.12f, 0, 24, 0).key(2).arm(-78, -62, 0).other(-10, 0, 30).fp(-0.62f, 0.12f, 0.05f, 0, 52, 0)
                .key(5).arm(-95, 40, 10).other(20, 0, 25).fp(0.25f, 0.24f, -0.42f, -8, -34, -14).key(9).arm(-60, 45, 15).fp(0.35f, 0.05f, -0.1f, 0, -30, -20).key(15).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        // ---- strength
        register(Abilities.POWER_PUNCH, null,
            Clip.start().key(2).arm(-35, 30, 12).other(-60, -20, 0).fp(0.12f, -0.06f, 0.4f, 12, -14, 0).fpOther(-0.05f, 0.08f, -0.1f, 0, 0, 0)
                .key(4).arm(-96, -12, 0).other(-25, 10, 8).fp(-0.3f, 0.2f, -0.62f, -8, 10, 0).fpOther(0.1f, -0.06f, 0.2f, 8, 0, 0)
                .key(6).key(12).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.THUNDERCLAP, null,
            Clip.start().key(4).arm(-88, 62, 0).other(-88, 62, 0).fp(0.42f, 0.16f, -0.25f, 0, -34, 0).fpOther(0.42f, 0.16f, -0.25f, 0, -34, 0)
                .key(6).arm(-92, -36, 0).other(-92, -36, 0).fp(-0.4f, 0.2f, -0.42f, 0, 26, 0).fpOther(-0.4f, 0.2f, -0.42f, 0, 26, 0)
                .key(9).arm(-94, -30, 0).other(-94, -30, 0).fp(-0.36f, 0.22f, -0.3f, 8, 22, 0).fpOther(-0.36f, 0.22f, -0.3f, 8, 22, 0)
                .key(16).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- telekinesis: an open hand floating, then a flick
        register(Abilities.TELEKINESIS,
            Clip.start().key(5).arm(-84, -4, 0).other(8, 0, 22).fp(-0.12f, 0.2f, -0.28f, -14, 0, 8)
                .key(15).arm(-88, 3, 3).other(12, 0, 26).fp(-0.09f, 0.225f, -0.3f, -11, 2, 12).key(25).arm(-84, -4, 0).other(8, 0, 22).fp(-0.12f, 0.2f, -0.28f, -14, 0, 8).loop(5).aims(),
            Clip.start().arm(-84, -4, 0).fp(-0.12f, 0.2f, -0.28f, -14, 0, 8).key(2).arm(-125, 10, 0).fp(0, 0.3f, 0.12f, 24, 0, 0).key(4.5f).arm(-72, -12, 0).fp(-0.18f, 0.1f, -0.52f, -24, 4, 0).key(11).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        // ---- magic: the hand follows the drawing (see below), then a push with both palms
        register(Abilities.CAST,
            Clip.start().key(4).arm(-88, -8, 0).other(-20, -20, 6).fp(-0.26f, 0.24f, -0.3f, -10, 6, 10).key(14).other(-24, -22, 8).key(24).other(-20, -20, 6).loop(4).aims(),
            Clip.start().arm(-88, -8, 0).other(-20, -20, 6).fp(-0.26f, 0.24f, -0.3f, -10, 6, 10).key(3).arm(-60, -28, 0).other(-60, -28, 0).fp(-0.15f, 0.08f, 0.2f, 10, 8, 0).fpOther(-0.15f, 0.08f, 0.2f, 10, 8, 0)
                .key(6).arm(-96, -10, 0).other(-96, -10, 0).fp(-0.2f, 0.22f, -0.52f, -16, 6, 0).fpOther(-0.2f, 0.22f, -0.52f, -16, 6, 0).key(9).key(16).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.READ_TOME,
            Clip.start().key(5).arm(-58, -28, 0).other(-58, -28, 0).key(40).arm(-58, -28, 0).key(43).arm(-66, -44, 0).key(48).arm(-58, -28, 0).loop(5),
            Clip.start().arm(-58, -28, 0).other(-58, -28, 0).key(6).arm(0, 0, 0).other(0, 0, 0));
        // ---- body gear, on and off
        register(Abilities.LEVITATE, null,
            Clip.start().key(5).arm(-20, -20, 4).other(-20, -20, 4).fp(-0.12f, -0.1f, 0.05f, 0, 0, 0).fpOther(-0.12f, -0.1f, 0.05f, 0, 0, 0)
                .key(12).arm(-30, 0, 85).other(-30, 0, 85).legs(12, -4).fp(0.3f, 0.3f, -0.25f, 0, 0, -28).fpOther(0.3f, 0.3f, -0.25f, 0, 0, -28)
                .key(17).key(24).arm(0, 0, 10).other(0, 0, 10).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // fists together at the chest, then the suit snaps on: arms down and out, chest forward
        register(Abilities.SUIT_UP, null,
            Clip.start().key(4).arm(-58, -44, 0).other(-58, -44, 0).fp(-0.4f, 0.08f, -0.02f, 6, 32, 8).fpOther(-0.4f, 0.08f, -0.02f, 6, 32, 8).key(8)
                .key(11).arm(14, 0, 34).other(14, 0, 34).legs(6, -6).fp(0.24f, -0.04f, -0.22f, -8, -8, -18).fpOther(0.24f, -0.04f, -0.22f, -8, -8, -18)
                .key(18).arm(10, 0, 28).other(10, 0, 28).key(25).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.HERO_VISION, null,
            Clip.start().key(4).arm(-138, -32, 0).fp(-0.12f, 0.42f, 0.05f, 24, 12, 26).key(10).arm(-142, -34, 0).fp(-0.13f, 0.44f, 0.05f, 26, 12, 28).key(16).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.SHRINK, null,
            Clip.start().key(4).arm(-60, 20, 30).other(-60, 20, 30).fp(0.2f, 0.2f, -0.2f, 0, -10, -10).fpOther(0.2f, 0.2f, -0.2f, 0, -10, -10)
                .key(9).arm(-62, -48, 0).other(-62, -48, 0).legs(-25, -25).fp(-0.42f, 0.05f, 0.05f, 6, 34, 10).fpOther(-0.42f, 0.05f, 0.05f, 6, 34, 10)
                .key(15).key(21).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.GROW, null,
            Clip.start().key(5).arm(-62, -48, 0).other(-62, -48, 0).legs(-15, -15).fp(-0.42f, 0, 0.1f, 6, 34, 10).fpOther(-0.42f, 0, 0.1f, 6, 34, 10)
                .key(11).arm(-150, 10, 48).other(-150, 10, 48).legs(10, -10).fp(0.36f, 0.42f, -0.2f, 6, -12, -22).fpOther(0.36f, 0.42f, -0.2f, 6, -12, -22)
                .key(18).arm(-155, 10, 52).other(-155, 10, 52).key(25).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
    }

    // ---------------------------------------------------------------- what's playing

    private static final class Track {
        Ability hold, act;
        int holdFrom, actFrom;
        boolean busy(int now) { return hold != null || act != null && now - actFrom < set(act).act.length(); }
    }

    private static final Map<Integer, Track[]> TRACKS = new HashMap<>();

    private static Set set(Ability a) { return ALL.getOrDefault(a, DEFAULT); }

    private static Track track(int entity, Side side) {
        return TRACKS.computeIfAbsent(entity, k -> new Track[]{new Track(), new Track()})[side.ordinal()];
    }

    /** A button went down (a) or up (null). */
    public static void hold(Player p, Side side, Ability a) {
        Track t = track(p.getId(), side);
        if (a == t.hold) return;
        if (a == null) act(p, side, t.hold);
        else { t.holdFrom = p.tickCount; t.act = null; }
        t.hold = a;
    }

    public static void act(Player p, Side side, Ability a) {
        Track t = track(p.getId(), side);
        t.act = a;
        t.actFrom = p.tickCount;
    }

    public static void clear() { TRACKS.clear(); }

    public static void tick(Minecraft mc) {
        TRACKS.entrySet().removeIf(e -> !(mc.level.getEntity(e.getKey()) instanceof Player p) || !e.getValue()[0].busy(p.tickCount) && !e.getValue()[1].busy(p.tickCount));
    }

    /** Is either side's animation moving this arm? */
    public static boolean moves(Player p, Side side) {
        Track[] t = TRACKS.get(p.getId());
        if (t == null) return false;
        if (t[side.ordinal()].busy(p.tickCount)) return true;
        Track o = t[1 - side.ordinal()];
        if (!o.busy(p.tickCount)) return false;
        Clip c = o.hold != null ? set(o.hold).hold : set(o.act).act;
        return c != null && c.both;
    }

    private record Now(Clip clip, float[] pose, float weight, Ability ability) {}

    /** The pose for one side at this moment. Weight eases it in and out over what the body was doing anyway. */
    private static Now now(Player p, Side side, float time) {
        Track[] all = TRACKS.get(p.getId());
        if (all == null) return null;
        Track t = all[side.ordinal()];
        if (t.hold != null) {
            Clip c = set(t.hold).hold;
            if (c == null) c = DEFAULT.hold;
            float at = time - t.holdFrom;
            return new Now(c, c.at(at), Mth.clamp(at / 3f, 0, 1), t.hold);
        }
        if (t.act == null) return null;
        Clip c = set(t.act).act;
        float at = time - t.actFrom, end = c.length();
        if (at >= end) return null;
        return new Now(c, c.at(at), Mth.clamp(Math.min((at + 1) / 2f, (end - at) / 5f), 0, 1), t.act);
    }

    // ---------------------------------------------------------------- third person

    /** Returns whether it changed anything (so the outer skin layers need copying). */
    public static boolean pose(PlayerModel<?> m, Player p, float time) {
        boolean any = false;
        if (Loadout.of(p).isOn(Abilities.LEVITATE) && !p.onGround()) { // floating
            float s = Mth.sin(time * 0.08f);
            for (Side side : Side.values()) turn(arm(m, side), side, -6 + 3 * s, 0, 16 + 4 * s, 0.8f, 0, 0);
            m.leftLeg.xRot = Mth.lerp(0.85f, m.leftLeg.xRot, rad(14 + 4 * s));
            m.rightLeg.xRot = Mth.lerp(0.85f, m.rightLeg.xRot, rad(-2 - 3 * s));
            any = true;
        }
        for (Side side : Side.values()) {
            boolean web = BodyMotion.line(p, side) != null && !p.onGround();
            Now n = now(p, side, time);
            if (n != null) {
                float[] v = n.pose;
                float hx = n.clip.aims ? m.head.xRot : 0, hy = n.clip.aims ? m.head.yRot : 0;
                turn(arm(m, side), side, v[0], v[1], v[2], n.weight, hx, hy);
                if (n.clip.both && now(p, side.opposite(), time) == null) turn(arm(m, side.opposite()), side.opposite(), v[3], v[4], v[5], n.weight, hx, hy);
                if (n.clip.legs && !p.onGround()) {
                    m.leftLeg.xRot = Mth.lerp(n.weight, m.leftLeg.xRot, rad(v[6]));
                    m.rightLeg.xRot = Mth.lerp(n.weight, m.rightLeg.xRot, rad(v[7]));
                }
                any = true;
            }
            if (web) { // whatever else, the arm is on the web
                turn(arm(m, side), side, -175, 0, 0, n == null ? 1 : Mth.clamp((n.weight - 0.2f) * 1.25f, 0, 1), 0, 0);
                m.leftLeg.xRot = 0.55f + Mth.sin(time * 0.12f) * 0.08f;
                m.rightLeg.xRot = -0.35f + Mth.cos(time * 0.12f) * 0.08f;
                any = true;
            }
        }
        return any;
    }

    private static ModelPart arm(PlayerModel<?> m, Side side) { return side == Side.LEFT ? m.leftArm : m.rightArm; }
    private static float rad(float deg) { return deg * Mth.DEG_TO_RAD; }

    private static void turn(ModelPart arm, Side side, float x, float y, float z, float w, float headX, float headY) {
        float k = side == Side.RIGHT ? 1 : -1;
        arm.xRot = Mth.lerp(w, arm.xRot, rad(x) + headX);
        arm.yRot = Mth.lerp(w, arm.yRot, rad(y) * k + headY);
        arm.zRot = Mth.lerp(w, arm.zRot, rad(z) * k);
    }

    // ---------------------------------------------------------------- first person

    /** {right, up, back, turn x, y, z} for one of your own arms, already mirrored for the left. */
    public static float[] firstPerson(Player p, Side side, float partial) {
        float time = p.tickCount + partial;
        float[] out = new float[6];
        Now own = now(p, side, time), other = now(p, side.opposite(), time);
        if (own != null) add(out, own, Clip.FP);
        else if (other != null && other.clip.both) add(out, other, Clip.FP_OTHER);
        if (own != null && own.ability == Abilities.CAST && Drawing.steady()) {
            double[] at = Drawing.tip(side);
            out[0] += (float) (at[0] * 0.32) * (side == Side.RIGHT ? 1 : -1);
            out[1] += (float) (at[1] * 0.3);
        }
        if (side == Side.LEFT) { out[0] = -out[0]; out[4] = -out[4]; out[5] = -out[5]; }
        return out;
    }

    private static void add(float[] out, Now n, int from) { for (int i = 0; i < 6; i++) out[i] += n.pose[from + i] * n.weight; }

    /** Poses are only for people without tracked arms. */
    public static boolean applies(Player p) { return !VR.isVR(p); }
}
