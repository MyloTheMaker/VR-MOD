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
        // ---- Voltage: a quick two-finger jab; a sprinter's launch; fingers to the goggles; crouch and burst
        register(Abilities.CHAIN_LIGHTNING, null,
            Clip.start().key(2).arm(-50, 25, 20).other(-30, 0, 10).fp(0.16f, 0.1f, 0.24f, 10, -18, -10).key(3.5f).arm(-96, -8, 0).fp(-0.2f, 0.22f, -0.5f, -8, 8, 6)
                .key(5).arm(-90, 4, 4).fp(-0.15f, 0.26f, -0.44f, -4, 2, -6).key(6.5f).arm(-98, -6, -3).fp(-0.21f, 0.2f, -0.5f, -9, 8, 8).key(8).arm(-92, 2, 2).fp(-0.17f, 0.23f, -0.46f, -5, 4, 0)
                .key(14).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.VOLT_DASH, null,
            Clip.start().key(1.5f).arm(-70, 0, 0).other(40, 0, 10).legs(-20, 30).fp(-0.1f, 0.12f, -0.35f, -6, 0, 0).fpOther(0.1f, -0.15f, 0.2f, 0, 0, 0)
                .key(4).arm(50, 0, 20).other(50, 0, 20).legs(35, 10).fp(0.26f, -0.12f, 0.2f, -16, 0, -14).fpOther(0.26f, -0.12f, 0.2f, -16, 0, -14).key(10)
                .key(16).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.OVERCLOCK, null,
            Clip.start().key(4).arm(-142, -30, 0).other(-142, -30, 0).fp(-0.12f, 0.42f, 0.02f, 24, 14, 22).fpOther(-0.12f, 0.42f, 0.02f, 24, 14, 22).key(8).key(10).arm(-120, 20, 30).other(-120, 20, 30).fp(0.2f, 0.36f, -0.15f, 10, -10, -10).fpOther(0.2f, 0.36f, -0.15f, 10, -10, -10)
                .key(18).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.SUPER_SPEED, null,
            Clip.start().key(5).arm(-50, 0, 6).other(40, 0, 6).legs(-15, 15).fp(-0.05f, 0.12f, -0.25f, 4, 0, 0).fpOther(0.05f, -0.1f, 0.2f, 0, 0, 0).key(9).arm(40, 0, 10).other(-50, 0, 10).fp(0.05f, -0.1f, 0.2f, 0, 0, 0).fpOther(-0.05f, 0.12f, -0.25f, 4, 0, 0)
                .key(15).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- Ember: an open palm shaking with the fire; arms crossed, then thrown wide; fists rising
        register(Abilities.FLAME_STREAM,
            Clip.start().key(3).arm(-88, -4, 0).other(-62, -36, 0).fp(-0.14f, 0.18f, -0.34f, -16, 4, 6).fpOther(-0.26f, 0.04f, -0.08f, 0, 14, 0).key(4.5f).arm(-90, -2, 2).fp(-0.132f, 0.19f, -0.325f, -14, 3, 8).key(6).arm(-87, -6, -2).fp(-0.147f, 0.172f, -0.345f, -17, 5, 4)
                .key(7.5f).arm(-88, -4, 0).fp(-0.14f, 0.18f, -0.34f, -16, 4, 6).loop(3).aims(),
            Clip.start().arm(-88, -4, 0).other(-62, -36, 0).fp(-0.14f, 0.18f, -0.34f, -16, 4, 6).fpOther(-0.26f, 0.04f, -0.08f, 0, 14, 0).key(3).arm(-105, 6, 4).fp(-0.06f, 0.26f, -0.1f, 14, 0, 0).key(10).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.FLAME_NOVA, null,
            Clip.start().key(3).arm(-78, -52, 0).other(-78, -52, 0).legs(-10, -10).fp(-0.44f, 0.1f, 0, 8, 36, 8).fpOther(-0.44f, 0.1f, 0, 8, 36, 8).key(5).arm(-88, 58, 20).other(-88, 58, 20).legs(8, 8).fp(0.42f, 0.24f, -0.34f, -6, -26, -16).fpOther(0.42f, 0.24f, -0.34f, -6, -26, -16)
                .key(10).arm(-84, 60, 22).other(-84, 60, 22).key(18).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.FLAME_AURA, null,
            Clip.start().key(4).arm(20, 0, 16).other(20, 0, 16).fp(0.1f, -0.2f, 0.05f, 0, 0, -8).fpOther(0.1f, -0.2f, 0.05f, 0, 0, -8).key(12).arm(-96, 20, 24).other(-96, 20, 24).fp(0.14f, 0.3f, -0.24f, 20, -4, -10).fpOther(0.14f, 0.3f, -0.24f, 20, -4, -10)
                .key(16).key(23).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.BLAZE_GLIDE, null,
            Clip.start().key(4).arm(-30, -30, 6).other(-30, -30, 6).fp(-0.3f, 0, 0, 0, 20, 0).fpOther(-0.3f, 0, 0, 0, 20, 0).key(9).arm(8, 0, 95).other(8, 0, 95).fp(0.4f, 0.3f, -0.2f, 0, -8, -34).fpOther(0.4f, 0.3f, -0.2f, 0, -8, -34)
                .key(14).key(21).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- Riptide: both hands on the hose; a scoop from below; a hand to the ear
        register(Abilities.WATER_JET,
            Clip.start().key(4).arm(-86, -8, 0).other(-80, -34, 0).fp(-0.2f, 0.16f, -0.3f, -8, 6, 0).fpOther(-0.32f, 0.12f, -0.26f, -4, 18, 0).key(7).arm(-88, -7, 1).fp(-0.195f, 0.168f, -0.27f, -7, 6, 1).key(10).arm(-86, -8, 0).fp(-0.2f, 0.16f, -0.3f, -8, 6, 0).loop(4).aims(),
            Clip.start().arm(-86, -8, 0).other(-80, -34, 0).fp(-0.2f, 0.16f, -0.3f, -8, 6, 0).fpOther(-0.32f, 0.12f, -0.26f, -4, 18, 0).key(8).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.TIDAL_WAVE, null,
            Clip.start().key(4).arm(38, 0, 14).other(38, 0, 14).legs(-14, 14).fp(0.06f, -0.24f, 0.3f, -10, 0, 0).fpOther(0.06f, -0.24f, 0.3f, -10, 0, 0).key(8).arm(-120, -6, 0).other(-120, -6, 0).fp(-0.1f, 0.4f, -0.36f, 16, 0, 0).fpOther(-0.1f, 0.4f, -0.36f, 16, 0, 0)
                .key(11).arm(-84, 0, 0).other(-84, 0, 0).fp(-0.12f, 0.16f, -0.56f, -20, 0, 0).fpOther(-0.12f, 0.16f, -0.56f, -20, 0, 0).key(14).key(21).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.SONAR, null,
            Clip.start().key(4).arm(-128, 18, 8).fp(0.1f, 0.4f, 0.1f, 28, -12, 0).key(14).arm(-130, 20, 8).fp(0.1f, 0.41f, 0.1f, 29, -12, 0).key(20).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.TORRENT, null,
            Clip.start().key(5).arm(-172, -8, 0).other(-172, -8, 0).fp(-0.28f, 0.36f, -0.4f, 0, 12, 0).fpOther(-0.28f, 0.36f, -0.4f, 0, 12, 0).key(12).arm(12, 0, 40).other(12, 0, 40).legs(14, -14).fp(0.3f, -0.12f, 0.1f, 0, 0, -20).fpOther(0.3f, -0.12f, 0.1f, 0, 0, -20)
                .key(19).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- Dusk: a backhand flick; straight down at the floor; the cape across; the hood pulled low
        register(Abilities.MOON_DISC, null,
            Clip.start().key(2).arm(-78, -66, 0).fp(-0.52f, 0.16f, 0.02f, 4, 48, 10).key(3.5f).arm(-88, 26, 6).fp(0.12f, 0.24f, -0.46f, -6, -22, -14).key(6).arm(-70, 40, 12).fp(0.26f, 0.12f, -0.2f, 0, -26, -18).key(12).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.SMOKE_BOMB, null,
            Clip.start().key(3).arm(-158, 6, 0).fp(0, 0.46f, 0, 26, 0, 0).key(5).arm(-46, -4, 0).legs(-8, 8).fp(-0.12f, -0.02f, -0.5f, -34, 4, 0).key(8).key(14).arm(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.SHADOW_STEP, null,
            Clip.start().key(2).arm(-84, -58, 0).other(-20, 0, 12).fp(-0.46f, 0.26f, 0.02f, 4, 40, 6).key(6).key(9).arm(-64, 46, 24).other(10, 0, 18).fp(0.34f, 0.14f, -0.14f, 0, -26, -20).key(16).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.VANISH, null,
            Clip.start().key(5).arm(-150, -16, 0).other(-150, -16, 0).fp(-0.1f, 0.5f, 0, 20, 10, 10).fpOther(-0.1f, 0.5f, 0, 20, 10, 10).key(10).arm(-118, -24, 0).other(-118, -24, 0).fp(-0.16f, 0.26f, 0, 10, 16, 10).fpOther(-0.16f, 0.26f, 0, 10, 16, 10).key(17).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- Bulwark: braced behind the wall; an uppercut out of the floor; knees and fists; chest out
        register(Abilities.BARRIER,
            Clip.start().key(3).arm(-92, -6, 0).other(-70, -44, 0).fp(-0.18f, 0.24f, -0.36f, -20, 6, 0).fpOther(-0.34f, 0.04f, -0.12f, 0, 22, 0).key(13).arm(-90, -6, 0).fp(-0.18f, 0.23f, -0.35f, -19, 6, 0).key(23).arm(-92, -6, 0).fp(-0.18f, 0.24f, -0.36f, -20, 6, 0).loop(3).aims(),
            Clip.start().arm(-92, -6, 0).other(-70, -44, 0).fp(-0.18f, 0.24f, -0.36f, -20, 6, 0).fpOther(-0.34f, 0.04f, -0.12f, 0, 22, 0).key(2).arm(-94, -4, 0).fp(-0.18f, 0.24f, -0.52f, -24, 6, 0).key(9).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.FISSURE, null,
            Clip.start().key(4).arm(-165, 0, 6).other(-20, 0, 16).fp(0.04f, 0.5f, 0.06f, 30, 0, 0).key(7).arm(-38, -8, 0).other(20, 0, 24).legs(-12, 12).fp(-0.16f, -0.14f, -0.42f, -40, 6, 0).key(9).arm(-34, -8, 0).fp(-0.16f, -0.18f, -0.4f, -42, 6, 0).key(13).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.ROCKET_LEAP, null,
            Clip.start().key(2).arm(30, 0, 10).other(30, 0, 10).fp(0.05f, -0.2f, 0.15f, 0, 0, 0).fpOther(0.05f, -0.2f, 0.15f, 0, 0, 0).key(5).arm(-170, 0, 4).other(14, 0, 14).legs(-46, 8).fp(-0.12f, 0.44f, -0.3f, 10, 0, 0).fpOther(0.14f, -0.16f, 0, -10, 0, -8)
                .key(14).key(20).arm(-30, 0, 40).other(-30, 0, 40).legs(-30, -10).key(28).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.FORTIFY, null,
            Clip.start().key(4).arm(-70, -48, 0).other(-70, -48, 0).fp(-0.4f, 0.14f, 0, 8, 34, 12).fpOther(-0.4f, 0.14f, 0, 8, 34, 12).key(6).arm(-66, -42, 0).other(-66, -42, 0).fp(-0.34f, 0.12f, 0.06f, 8, 28, 10).fpOther(-0.34f, 0.12f, 0.06f, 8, 28, 10).key(8).arm(-72, -50, 0).other(-72, -50, 0).fp(-0.42f, 0.15f, -0.02f, 8, 36, 12).fpOther(-0.42f, 0.15f, -0.02f, 8, 36, 12)
                .key(12).arm(-30, 30, 36).other(-30, 30, 36).fp(0.24f, 0, -0.14f, 0, -14, -14).fpOther(0.24f, 0, -0.14f, 0, -14, -14).key(21).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- Stardust: a gentle toss; closing a fist on nothing; pulling the sky down; rising
        register(Abilities.STAR_SHOT, null,
            Clip.start().key(2).arm(-60, 14, 10).fp(0.06f, 0.06f, 0.18f, 16, -8, 0).key(4).arm(-100, -4, 0).fp(-0.14f, 0.28f, -0.44f, -12, 4, 10).key(6).key(12).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.GRAVITY_WELL, null,
            Clip.start().key(3).arm(-92, 6, 0).other(-92, 6, 0).fp(-0.08f, 0.22f, -0.42f, -10, 0, 0).fpOther(-0.08f, 0.22f, -0.42f, -10, 0, 0).key(9).arm(-86, -34, 0).other(-86, -34, 0).fp(-0.34f, 0.18f, -0.3f, -2, 22, 14).fpOther(-0.34f, 0.18f, -0.3f, -2, 22, 14)
                .key(13).key(19).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.STARFALL, null,
            Clip.start().key(5).arm(-172, 8, 12).other(-172, 8, 12).fp(0.08f, 0.56f, -0.16f, 14, -4, -6).fpOther(0.08f, 0.56f, -0.16f, 14, -4, -6).key(9).key(13).arm(-60, -6, 8).other(-60, -6, 8).fp(-0.08f, 0.04f, -0.36f, -26, 4, 0).fpOther(-0.08f, 0.04f, -0.36f, -26, 4, 0)
                .key(16).key(23).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.COMET_FLIGHT, null,
            Clip.start().key(4).arm(16, 0, 12).other(16, 0, 12).fp(0.06f, -0.18f, 0.08f, 0, 0, -6).fpOther(0.06f, -0.18f, 0.08f, 0, 0, -6).key(9).arm(-174, 0, 0).legs(8, -4).fp(-0.12f, 0.44f, -0.34f, 4, 0, 0).key(15).key(22).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- shadows: a slow, open hand reaching out; a lift of both; a head bowed into the dark
        register(Abilities.ENGULF,
            Clip.start().key(6).arm(-82, -6, 4).other(6, 0, 10).fp(-0.16f, 0.2f, -0.36f, -4, 6, 16).key(18).arm(-86, 4, 2).fp(-0.12f, 0.215f, -0.38f, -7, 2, 10).key(30).arm(-82, -6, 4).fp(-0.16f, 0.2f, -0.36f, -4, 6, 16).loop(6).aims(),
            Clip.start().arm(-82, -6, 4).fp(-0.16f, 0.2f, -0.36f, -4, 6, 16).key(3).arm(-70, -20, 0).fp(-0.22f, 0.1f, -0.2f, 12, 14, 24).key(14).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.RELEASE_SHADOWS, null,
            Clip.start().key(4).arm(-30, 0, 10).other(-30, 0, 10).fp(0, -0.12f, -0.2f, -14, 0, 0).fpOther(0, -0.12f, -0.2f, -14, 0, 0).key(13).arm(-112, 12, 14).other(-112, 12, 14).fp(0.05f, 0.36f, -0.34f, 16, -4, -6).fpOther(0.05f, 0.36f, -0.34f, 16, -4, -6)
                .key(18).key(26).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.SHADE_FORM, null,
            Clip.start().key(6).arm(-120, -30, 0).other(-120, -30, 0).fp(-0.3f, 0.34f, 0, 14, 20, 16).fpOther(-0.3f, 0.34f, 0, 14, 20, 16).key(12).key(20).arm(8, 0, 14).other(8, 0, 14).fp(0.05f, -0.1f, 0, 0, 0, -6).fpOther(0.05f, -0.1f, 0, 0, 0, -6).key(27).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- Frost: a stiff palm; both hands shoved out; a sweep along the floor
        register(Abilities.ICE_BEAM,
            Clip.start().key(3).arm(-90, -4, 0).other(-20, -30, 0).fp(-0.15f, 0.19f, -0.34f, -12, 4, -10).key(12).arm(-88, -4, 0).fp(-0.147f, 0.195f, -0.33f, -11, 4, -9).key(21).arm(-90, -4, 0).fp(-0.15f, 0.19f, -0.34f, -12, 4, -10).loop(3).aims(),
            Clip.start().arm(-90, -4, 0).other(-20, -30, 0).fp(-0.15f, 0.19f, -0.34f, -12, 4, -10).key(8).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.FROST_BURST, null,
            Clip.start().key(3).arm(-50, -20, 0).other(-50, -20, 0).fp(-0.12f, 0.08f, 0.22f, 10, 8, 0).fpOther(-0.12f, 0.08f, 0.22f, 10, 8, 0).key(5).arm(-92, 8, 0).other(-92, 8, 0).legs(-14, 14).fp(-0.06f, 0.22f, -0.54f, -22, 0, 0).fpOther(-0.06f, 0.22f, -0.54f, -22, 0, 0)
                .key(10).key(17).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.FROST_PATH, null,
            Clip.start().key(4).arm(-40, -40, 10).fp(-0.34f, -0.02f, -0.2f, -24, 24, 0).key(9).arm(-36, 40, 20).fp(0.24f, -0.04f, -0.26f, -26, -20, 0).key(16).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        // ---- Photon: slashing back and forth; a fencer's thrust
        register(Abilities.PHOTON_BLADE,
            Clip.start().key(2).arm(-90, 30, 0).fp(0.08f, 0.14f, -0.3f, -8, -14, -16).key(6.5f).arm(-84, -46, 0).fp(-0.3f, 0.12f, -0.34f, -8, 24, 18).key(11).arm(-96, 34, 0).fp(0.1f, 0.18f, -0.3f, -8, -16, -18).loop(2),
            Clip.start().arm(-90, 30, 0).fp(0.08f, 0.14f, -0.3f, -8, -14, -16).key(8).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.PHOTON_LANCE, null,
            Clip.start().key(2).arm(-66, 26, 10).other(10, 0, 20).fp(0.16f, 0.08f, 0.26f, 4, -10, 0).key(3.5f).arm(-93, -4, 0).other(30, 0, 24).legs(-18, 18).fp(-0.16f, 0.2f, -0.6f, -10, 5, 0).key(7).key(14).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        // ---- Rift: drawing a circle; wiping it away
        register(Abilities.RIFT, null,
            Clip.start().key(2).arm(-120, 0, 0).fp(-0.06f, 0.38f, -0.36f, 6, 0, 0).key(4).arm(-90, 30, 0).fp(0.12f, 0.2f, -0.42f, -4, -12, -12).key(6).arm(-62, 0, 0).fp(-0.06f, 0.02f, -0.42f, -14, 0, 0).key(8).arm(-90, -34, 0).fp(-0.28f, 0.2f, -0.42f, -4, 16, 12)
                .key(10).arm(-116, -6, 0).fp(-0.1f, 0.36f, -0.4f, 4, 4, 0).key(17).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.CLOSE_RIFTS, null,
            Clip.start().key(3).arm(-84, 36, 0).fp(0.14f, 0.18f, -0.36f, -4, -16, 0).key(6).arm(-80, -50, 0).fp(-0.4f, 0.14f, -0.32f, -4, 28, 14).key(13).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        // ---- Chrono: a raised palm that stops; the hand winding back
        register(Abilities.TIME_LOCK, null,
            Clip.start().key(2).arm(-96, 0, 0).fp(-0.12f, 0.28f, -0.44f, -26, 4, 0).key(9).key(15).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.REWIND, null,
            Clip.start().key(3).arm(-86, -40, 0).other(-70, -46, 0).fp(-0.3f, 0.2f, -0.2f, 0, 20, 30).fpOther(-0.36f, 0.06f, -0.12f, 0, 26, 0).key(6).arm(-82, -44, 0).fp(-0.32f, 0.16f, -0.16f, 0, 22, -30).key(9).arm(-86, -40, 0).fp(-0.3f, 0.2f, -0.2f, 0, 20, 40).key(12).arm(-60, 20, 20).other(-60, 20, 20)
                .key(20).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        // ---- backs: thumbs on the straps; thrown back by the burn; bracing for the launch; a shrug; arms up; calling it down
        register(Abilities.JET_FLIGHT, null,
            Clip.start().key(4).arm(-46, -30, 0).other(-46, -30, 0).fp(-0.18f, 0, 0.06f, 14, 14, 0).fpOther(-0.18f, 0, 0.06f, 14, 14, 0).key(9).key(16).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.AFTERBURNER, null,
            Clip.start().key(2).arm(-60, -10, 0).other(-60, -10, 0).fp(-0.1f, 0.12f, -0.2f, 0, 6, 0).fpOther(-0.1f, 0.12f, -0.2f, 0, 6, 0).key(5).arm(58, 0, 12).other(58, 0, 12).legs(20, 28).fp(0.18f, -0.18f, 0.24f, -20, 0, -8).fpOther(0.18f, -0.18f, 0.24f, -20, 0, -8)
                .key(14).key(22).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.MISSILE_SWARM, null,
            Clip.start().key(3).arm(-80, 0, 0).other(18, 0, 26).legs(-16, 16).fp(-0.12f, 0.2f, -0.44f, -8, 4, 0).key(18).key(25).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.AUTO_TURRET, null,
            Clip.start().key(4).arm(-150, 20, 0).fp(0.1f, 0.44f, 0.1f, 26, -14, 0).key(8).key(14).arm(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        register(Abilities.HELPER_ARMS, null,
            Clip.start().key(4).arm(16, 0, 10).other(16, 0, 10).fp(0.05f, -0.16f, 0.06f, 0, 0, 0).fpOther(0.05f, -0.16f, 0.06f, 0, 0, 0).key(9).arm(-24, 24, 44).other(-24, 24, 44).fp(0.22f, 0.04f, -0.16f, 0, -10, -16).fpOther(0.22f, 0.04f, -0.16f, 0, -10, -16)
                .key(14).key(21).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.UPDRAFT, null,
            Clip.start().key(3).arm(20, 0, 24).other(20, 0, 24).fp(0.1f, -0.22f, 0.04f, 0, 0, 0).fpOther(0.1f, -0.22f, 0.04f, 0, 0, 0).key(6).arm(-168, 0, 18).other(-168, 0, 18).legs(10, -6).fp(0.06f, 0.5f, -0.26f, 10, 0, -8).fpOther(0.06f, 0.5f, -0.26f, 10, 0, -8)
                .key(13).key(21).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.TEMPEST, null,
            Clip.start().key(6).arm(-170, 6, 8).other(-30, 0, 34).fp(0, 0.56f, -0.14f, 16, 0, 0).key(12).key(15).arm(-78, -4, 0).other(-10, 0, 30).fp(-0.14f, 0.12f, -0.5f, -24, 4, 0).key(20).key(27).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0));
        // ---- all kinds of heroes
        // ---- tech
        register(Abilities.RADAR, null, Clip.start().key(4).arm(-66, -52, 0).other(-40, -46, 0).fp(-0.34f, 0.24f, -0.12f, 10, 46, 0).fpOther(-0.2f, 0.02f, -0.1f, 0, 30, 0).key(13).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.HOLO_MAP, null, Clip.start().key(4).arm(-66, -52, 0).other(-40, -46, 0).fp(-0.34f, 0.24f, -0.12f, 10, 46, 0).fpOther(-0.2f, 0.02f, -0.1f, 0, 30, 0).key(13).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.TARGET_SCAN, null, Clip.start().key(3).arm(-144, -28, 0).fp(-0.1f, 0.42f, 0.06f, 24, 12, 22).key(5).arm(-150, -20, 0).fp(-0.06f, 0.46f, 0.12f, 30, 8, 20).key(10).key(17).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.VISOR_HUD, null, Clip.start().key(3).arm(-144, -28, 0).fp(-0.1f, 0.42f, 0.06f, 24, 12, 22).key(5).arm(-150, -20, 0).fp(-0.06f, 0.46f, 0.12f, 30, 8, 20).key(10).key(17).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.WAYPOINT, null, Clip.start().key(2.5f).arm(-94, 0, 0).other(6, 0, 10).fp(-0.12f, 0.22f, -0.44f, -6, 4, 0).key(9).key(16).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.DRONE_STRIKE, null, Clip.start().key(2.5f).arm(-94, 0, 0).other(6, 0, 10).fp(-0.12f, 0.22f, -0.44f, -6, 4, 0).key(9).key(16).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.DRONE, null, Clip.start().key(3).arm(-150, -10, 10).other(8, 0, 12).fp(0.02f, 0.48f, 0.1f, 20, 0, 10).key(7).arm(-110, 20, 10).fp(0.1f, 0.34f, -0.3f, 0, -14, -6).key(10).key(18).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.DRILL, Clip.start().key(3).arm(-92, -8, 0).other(-76, -44, 0).fp(-0.12f, 0.16f, -0.24f, 0, 4, 0).fpOther(-0.36f, 0.08f, -0.2f, 0, 40, 0).legs(-18, 18).key(4).arm(-90, -7, 1).fp(-0.115f, 0.166f, -0.246f, 1, 4, 1).key(5).arm(-93, -9, -1).fp(-0.125f, 0.156f, -0.234f, -1, 4, -1).key(6).arm(-92, -8, 0).fp(-0.12f, 0.16f, -0.24f, 0, 4, 0).loop(3).aims(), Clip.start().arm(-92, -8, 0).other(-76, -44, 0).fp(-0.12f, 0.16f, -0.24f, 0, 4, 0).fpOther(-0.36f, 0.08f, -0.2f, 0, 40, 0).key(8).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.ORE_SCAN, null, Clip.start().key(3).arm(-150, 0, 0).other(10, 0, 14).fp(0, 0.44f, 0.04f, 20, 0, 0).key(5).arm(-24, 0, 0).legs(-24, 24).fp(-0.04f, -0.2f, -0.24f, -50, 0, 0).key(12).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.SONIC_WAVE, Clip.start().key(3).arm(-94, 0, 0).other(-54, -40, 0).fp(-0.12f, 0.2f, -0.3f, -4, 4, 0).fpOther(-0.34f, 0.02f, -0.14f, 0, 36, 0).legs(-18, 18).key(4).arm(-86, 0, 0).fp(-0.12f, 0.24f, -0.16f, 4, 4, 0).key(8).arm(-94, 0, 0).fp(-0.12f, 0.2f, -0.3f, -4, 4, 0).loop(3).aims(), Clip.start().arm(-94, 0, 0).other(-54, -40, 0).fp(-0.12f, 0.2f, -0.3f, -4, 4, 0).key(8).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.BASS_DROP, null, Clip.start().key(5).arm(-165, 0, 12).other(-165, 0, 12).fp(0, 0.46f, -0.06f, 14, 0, 0).fpOther(0, 0.46f, -0.06f, 14, 0, 0).key(13).arm(-172, 0, 16).other(-172, 0, 16).key(16).arm(-30, 0, 16).other(-30, 0, 16).legs(-30, 26).fp(0.02f, -0.24f, -0.3f, -44, 0, 0).fpOther(0.02f, -0.24f, -0.3f, -44, 0, 0).key(24).key(32).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.LOW_GRAVITY, null, Clip.start().key(8).arm(-20, 0, 62).other(-20, 0, 62).legs(10, -6).fp(0.14f, 0.16f, -0.08f, 6, 0, -16).fpOther(0.14f, 0.16f, -0.08f, 6, 0, -16).key(14).key(26).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.GRAVITY_CRUSH, null, Clip.start().key(4).arm(-160, 0, 0).other(8, 0, 14).fp(-0.06f, 0.48f, -0.2f, 16, 0, 0).key(7).arm(-54, 0, 0).legs(-16, 16).fp(-0.1f, -0.12f, -0.44f, -44, 0, 0).key(20).key(28).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.ARROW_RAIN, null, Clip.start().key(3).arm(-150, 0, 0).other(-30, -30, 0).legs(-14, 14).fp(-0.06f, 0.38f, -0.3f, 26, 0, 0).key(4.5f).arm(-162, 0, 0).fp(-0.06f, 0.34f, -0.12f, 38, 0, 0).key(11).key(19).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.BLAST_ARROW, null, Clip.start().key(2).arm(-92, 0, 0).other(-50, -34, 0).fp(-0.12f, 0.2f, -0.44f, -6, 4, 0).key(3.5f).arm(-108, 0, 0).fp(-0.08f, 0.28f, -0.16f, 14, 0, 0).key(7).key(14).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.HOVERBOARD, null, Clip.start().key(3).arm(-120, 20, 20).fp(0.1f, 0.4f, 0.1f, 20, -10, 0).key(6).arm(10, 0, 10).legs(-34, -20).fp(0.04f, -0.26f, -0.1f, -30, 0, 0).key(10).key(18).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.KICKFLIP, null, Clip.start().key(3).arm(20, 0, 40).other(20, 0, 40).legs(-44, -44).fp(0.14f, -0.1f, 0.1f, 0, 0, -10).fpOther(0.14f, -0.1f, 0.1f, 0, 0, -10).key(8).arm(-40, 0, 80).other(-40, 0, 80).legs(-60, -20).fp(0.16f, 0.22f, -0.14f, 8, 0, -24).fpOther(0.16f, 0.22f, -0.14f, 8, 0, -24).key(12).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.HEAL_FIELD, null, Clip.start().key(4).arm(-30, 0, 10).other(-30, 0, 10).legs(-30, 24).fp(-0.04f, -0.16f, -0.24f, -40, 0, 0).fpOther(-0.04f, -0.16f, -0.24f, -40, 0, 0).key(12).arm(-70, 0, 30).other(-70, 0, 30).fp(0.04f, 0.16f, -0.24f, 0, 0, 0).fpOther(0.04f, 0.16f, -0.24f, 0, 0, 0).key(16).key(26).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.ADRENALINE, null, Clip.start().key(3).arm(-120, 10, 10).fp(0, 0.4f, 0, 10, 0, 0).key(5).arm(-58, -56, 0).other(10, 0, 20).fp(-0.4f, -0.02f, 0.02f, 0, 60, 0).key(12).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.DECOY, null, Clip.start().key(4).arm(-70, -30, 0).other(-70, -30, 0).fp(-0.2f, 0.1f, -0.12f, 0, 20, 0).fpOther(-0.2f, 0.1f, -0.12f, 0, 20, 0).key(9).arm(-86, 16, 0).other(-86, 16, 0).fp(0.04f, 0.2f, -0.42f, 0, -10, 0).fpOther(0.04f, 0.2f, -0.42f, 0, -10, 0).key(14).key(22).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.FLASHBANG, null, Clip.start().key(2).arm(-165, 0, 10).other(-40, 0, 0).fp(0.04f, 0.42f, 0.14f, 26, 0, 0).key(5).arm(-50, -10, 0).legs(18, -18).fp(-0.12f, 0.02f, -0.5f, -30, 6, 0).key(8).key(15).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.WHIP_CRACK, null, Clip.start().key(1).arm(-160, 20, 10).other(6, 0, 14).fp(0.12f, 0.44f, 0.08f, 26, -12, -10).key(3).arm(-80, -14, 0).legs(-16, 16).fp(-0.2f, 0.06f, -0.5f, -22, 12, 8).key(6).key(12).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.WHIP_GRAB, null, Clip.start().key(2).arm(-92, 0, 0).other(6, 0, 14).fp(-0.12f, 0.2f, -0.5f, -8, 4, 0).key(4).key(7).arm(-40, 30, 14).legs(-26, 22).fp(0.12f, 0.02f, 0.24f, 10, -10, 0).key(11).key(18).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.VENOM_SPIT, null, Clip.start().key(2).arm(-94, 0, 0).fp(-0.12f, 0.22f, -0.44f, 12, 4, 0).key(4).arm(-86, 0, 0).fp(-0.12f, 0.2f, -0.3f, 24, 4, 0).key(6).key(12).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.TOXIC_CLOUD, null, Clip.start().key(3).arm(-80, -60, 0).other(-10, 0, 12).fp(-0.5f, 0.14f, -0.2f, 0, 40, 0).key(9).arm(-84, 40, 0).fp(0.2f, 0.16f, -0.34f, 0, -30, 0).key(12).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.MECH_SENTRY, null, Clip.start().key(5).arm(-168, 0, 14).other(8, 0, 12).fp(0, 0.46f, -0.16f, 24, 0, 0).key(18).arm(-160, 0, 10).fp(0, 0.44f, -0.2f, 20, 0, 0).key(28).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.MECH_CASE, null, Clip.start().key(4).arm(-30, 0, 16).other(-20, 0, 10).fp(0.02f, 0.04f, -0.22f, -10, 0, 0).key(11).arm(-62, -42, 0).other(-62, -42, 0).fp(-0.36f, 0.04f, -0.1f, 4, 34, 0).fpOther(-0.36f, 0.04f, -0.1f, 4, 34, 0).key(17).key(24).arm(-40, 10, 46).other(-40, 10, 46).legs(4, -4).fp(0.1f, 0.18f, -0.34f, 0, -8, -10).fpOther(0.1f, 0.18f, -0.34f, 0, -8, -10).key(50).arm(-24, 0, 36).other(-24, 0, 36).fp(0.06f, 0.12f, -0.26f, 0, -4, -6).fpOther(0.06f, 0.12f, -0.26f, 0, -4, -6).key(60).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.MECH_PARTS, null, Clip.start().key(5).arm(-86, 20, 0).other(-86, 20, 0).legs(6, -6).fp(0.02f, 0.18f, -0.4f, 0, -6, 0).fpOther(0.02f, 0.18f, -0.4f, 0, -6, 0).key(24).arm(-30, 0, 66).other(-30, 0, 66).fp(0.04f, 0.16f, -0.36f, 0, -6, -4).fpOther(0.04f, 0.16f, -0.36f, 0, -6, -4).key(70).arm(-20, 0, 50).other(-20, 0, 50).key(76).arm(12, 0, 26).other(12, 0, 26).fp(0.12f, -0.02f, -0.12f, -6, 0, -10).fpOther(0.12f, -0.02f, -0.12f, -6, 0, -10).key(88).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.MECH_NANO, null, Clip.start().key(3).arm(-64, -46, 0).fp(-0.38f, 0.1f, -0.04f, 4, 34, 0).key(8).key(16).arm(-34, 0, 40).other(-34, 0, 40).fp(0.02f, 0.18f, -0.34f, 0, -4, 0).fpOther(0.02f, 0.18f, -0.34f, 0, -4, 0).key(50).arm(-26, 0, 32).other(-26, 0, 32).key(62).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.FACEPLATE, null, Clip.start().key(3).arm(-144, -28, 0).fp(-0.1f, 0.42f, 0.06f, 24, 12, 22).key(6).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.CHEST_BEAM, // chest out, arms back
            Clip.start().key(5).arm(38, 0, 34).other(38, 0, 34).legs(-14, 14).fp(0.2f, -0.2f, 0.06f, -10, 0, -18).fpOther(0.2f, -0.2f, 0.06f, -10, 0, -18).key(6).arm(40, 0, 35).other(40, 0, 35).key(7).arm(38, 0, 34).other(38, 0, 34).loop(2),
            Clip.start().arm(38, 0, 34).other(38, 0, 34).legs(-14, 14).fp(0.2f, -0.2f, 0.06f, -10, 0, -18).fpOther(0.2f, -0.2f, 0.06f, -10, 0, -18).key(9).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.LASER_EYES, Clip.start().key(3).arm(18, 0, 20).other(18, 0, 20).fp(0.12f, -0.2f, 0.08f, 0, 0, -8).fpOther(0.12f, -0.2f, 0.08f, 0, 0, -8).key(9).arm(22, 0, 23).other(22, 0, 23).fp(0.13f, -0.19f, 0.09f, 0, 0, -9).fpOther(0.13f, -0.19f, 0.09f, 0, 0, -9).key(15).arm(18, 0, 20).other(18, 0, 20).fp(0.12f, -0.2f, 0.08f, 0, 0, -8).fpOther(0.12f, -0.2f, 0.08f, 0, 0, -8).loop(3), Clip.start().arm(18, 0, 20).other(18, 0, 20).fp(0.12f, -0.2f, 0.08f, 0, 0, -8).fpOther(0.12f, -0.2f, 0.08f, 0, 0, -8).key(8).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.OPTIC_BLAST, null, Clip.start().key(3).arm(-144, -28, 0).other(24, 0, 16).fp(-0.1f, 0.42f, 0.06f, 24, 12, 22).key(5).arm(-150, -20, 0).legs(-14, 14).fp(-0.06f, 0.46f, 0.12f, 30, 8, 20).key(10).key(17).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.SPIRIT_WAVE, Clip.start().key(5).arm(-20, -40, 0).other(-34, -58, 0).fp(0.02f, -0.02f, 0.02f, 14, 20, 10).fpOther(-0.44f, 0, -0.1f, 10, 50, 0).legs(-16, 16).key(6).arm(-21, -41, 1).key(7).arm(-19, -39, -1).key(8).arm(-20, -40, 0).loop(5), Clip.start().arm(-20, -40, 0).other(-34, -58, 0).fp(0.02f, -0.02f, 0.02f, 14, 20, 10).fpOther(-0.44f, 0, -0.1f, 10, 50, 0).legs(-16, 16).key(2).arm(-92, -14, 0).other(-92, -14, 0).fp(-0.24f, 0.2f, -0.52f, -18, 10, 0).fpOther(-0.24f, 0.2f, -0.52f, -18, 10, 0).legs(-20, 20).key(16).key(24).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.SPIRIT_FLURRY, Clip.start().key(2).arm(-94, 0, 0).other(-50, -24, 0).fp(-0.14f, 0.22f, -0.5f, -14, 4, 0).fpOther(-0.06f, 0.06f, 0.14f, 6, 4, 0).key(4.5f).arm(-50, -24, 0).other(-94, 0, 0).fp(-0.06f, 0.06f, 0.14f, 6, 4, 0).fpOther(-0.14f, 0.22f, -0.5f, -14, 4, 0).key(7).arm(-94, 0, 0).other(-50, -24, 0).fp(-0.14f, 0.22f, -0.5f, -14, 4, 0).fpOther(-0.06f, 0.06f, 0.14f, 6, 4, 0).loop(2).aims(), Clip.start().arm(-94, 0, 0).fp(-0.14f, 0.22f, -0.5f, -14, 4, 0).key(8).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.LONG_PUNCH, null, Clip.start().key(1.5f).arm(-30, 34, 10).other(-50, -20, 0).fp(0.12f, -0.02f, 0.3f, 10, -10, 0).key(3).arm(-94, -4, 0).other(20, 0, 14).legs(-18, 18).fp(-0.16f, 0.2f, -0.44f, -6, 5, 0).key(9).key(15).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.SLINGSHOT, Clip.start().key(6).arm(-100, 6, 0).other(-100, 6, 0).fp(-0.1f, 0.2f, -0.1f, 0, 0, 0).fpOther(-0.1f, 0.2f, -0.1f, 0, 0, 0).legs(-24, 20).key(24).arm(-112, 10, 0).other(-112, 10, 0).fp(-0.06f, 0.24f, 0.16f, 6, 0, 0).fpOther(-0.06f, 0.24f, 0.16f, 6, 0, 0).legs(-34, 26).key(25).arm(-111, 11, 1).other(-111, 11, 1).fp(-0.055f, 0.245f, 0.16f, 6, 0, 1).fpOther(-0.055f, 0.245f, 0.16f, 6, 0, 1).key(26).arm(-112, 10, 0).other(-112, 10, 0).fp(-0.06f, 0.24f, 0.16f, 6, 0, 0).fpOther(-0.06f, 0.24f, 0.16f, 6, 0, 0).loop(24), Clip.start().arm(-112, 10, 0).other(-112, 10, 0).fp(-0.06f, 0.24f, 0.16f, 6, 0, 0).fpOther(-0.06f, 0.24f, 0.16f, 6, 0, 0).legs(-34, 26).key(3).arm(-172, 0, 6).other(-172, 0, 6).fp(-0.04f, 0.42f, -0.44f, -10, 0, 0).fpOther(-0.04f, 0.42f, -0.44f, -10, 0, 0).legs(24, 14).key(14).key(24).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.CLAW_SLASH, null, Clip.start().key(1.5f).arm(-130, 44, 10).other(-20, 0, 10).fp(0.22f, 0.36f, -0.06f, 16, -20, -20).key(4).arm(-46, -54, 0).fp(-0.42f, -0.06f, -0.4f, -20, 28, 24).key(6).key(12).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.POUNCE, null, Clip.start().key(2).arm(20, 0, 20).other(20, 0, 20).fp(0.1f, -0.18f, 0.12f, 0, 0, 0).fpOther(0.1f, -0.18f, 0.12f, 0, 0, 0).legs(-30, -30).key(5).arm(-140, 14, 10).other(-140, 14, 10).fp(0.06f, 0.34f, -0.34f, 14, -6, -8).fpOther(0.06f, 0.34f, -0.34f, 14, -6, -8).legs(30, 20).key(12).arm(-60, -20, 0).other(-60, -20, 0).fp(-0.12f, 0.02f, -0.44f, -26, 8, 0).fpOther(-0.12f, 0.02f, -0.44f, -26, 8, 0).key(20).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.THROWING_STARS, null, Clip.start().key(1.5f).arm(-70, -66, 0).other(-10, 0, 14).fp(-0.5f, 0.12f, 0.02f, 0, 44, 0).key(4).arm(-92, 26, 6).fp(0.14f, 0.2f, -0.5f, -8, -22, -14).key(6).key(12).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.SHADOW_CLONES, null, Clip.start().key(3).arm(-82, -42, 0).other(-82, -42, 0).fp(-0.4f, 0.2f, -0.2f, 0, 30, 0).fpOther(-0.4f, 0.2f, -0.2f, 0, 30, 0).key(6).arm(-86, -44, 0).other(-86, -44, 0).fp(-0.41f, 0.23f, -0.22f, 4, 31, 0).fpOther(-0.41f, 0.23f, -0.22f, 4, 31, 0).key(12).arm(-82, -42, 0).other(-82, -42, 0).fp(-0.4f, 0.2f, -0.2f, 0, 30, 0).fpOther(-0.4f, 0.2f, -0.2f, 0, 30, 0).key(19).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.LIGHT_FIST, null, Clip.start().key(3).arm(-40, 30, 10).other(-10, 0, 16).fp(0.12f, 0.02f, 0.28f, 10, -10, 0).key(5).arm(-94, -4, 0).other(20, 0, 20).legs(-20, 20).fp(-0.16f, 0.22f, -0.58f, -8, 5, 0).key(12).key(19).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.LIGHT_DOME, null, Clip.start().key(4).arm(-60, -30, 0).fp(-0.2f, 0.06f, -0.1f, 0, 14, 0).key(8).arm(-174, 0, 4).other(14, 0, 18).fp(-0.02f, 0.54f, -0.24f, 14, 0, 0).key(16).key(24).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.GRAPPLE, null, Clip.start().key(2).arm(-94, 0, 0).other(10, 0, 16).fp(-0.12f, 0.22f, -0.44f, -6, 4, 0).key(4).arm(-150, 0, 0).legs(20, 8).fp(-0.06f, 0.38f, -0.3f, 10, 0, 0).key(14).key(21).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.STICKY_BOMB, null, Clip.start().key(2).arm(-92, 0, 0).fp(-0.12f, 0.2f, -0.44f, -6, 4, 0).key(3.5f).arm(-110, 0, 0).fp(-0.08f, 0.28f, -0.2f, 14, 0, 0).key(6).key(13).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        // ---- the second powers
        register(Abilities.SHIELD_CHARGE, null, Clip.start().key(2).arm(-80, -30, 0).other(30, 0, 14).legs(-24, 24).fp(-0.4f, 0.14f, -0.3f, 0, 20, 0).fpOther(0.1f, -0.16f, 0.2f, 0, 0, 0).key(6).legs(24, -24).key(10).legs(-20, 20).key(12).key(19).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.FORCE_PUSH, null, Clip.start().key(3).arm(-56, -14, 0).other(10, 0, 18).fp(-0.06f, 0.08f, 0.26f, 14, 6, 0).key(4.5f).arm(-94, 0, 0).legs(-16, 16).fp(-0.14f, 0.22f, -0.6f, -26, 4, 0).key(9).key(16).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.CLOAK_SWEEP, null, Clip.start().key(3).arm(-60, -60, 0).other(-60, -60, 0).fp(-0.4f, 0.06f, 0, 0, 36, 10).fpOther(-0.4f, 0.06f, 0, 0, 36, 10).legs(-10, 10).key(6).arm(-70, 62, 30).other(-70, 62, 30).fp(0.44f, 0.16f, -0.26f, 0, -34, -20).fpOther(0.44f, 0.16f, -0.26f, 0, -34, -20).legs(12, -12).key(10).key(18).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.GRAB_TOSS, null, Clip.start().key(3).arm(-92, 0, 0).other(16, 0, 30).fp(-0.14f, 0.2f, -0.44f, -16, 4, 8).key(8).arm(-70, -20, 0).fp(-0.18f, 0.2f, -0.12f, 8, 10, 0).key(17).arm(-120, 10, 0).fp(0, 0.36f, 0.1f, 24, 0, 0).key(20).arm(-70, -8, 0).legs(-16, 16).fp(-0.16f, 0.1f, -0.54f, -24, 4, 0).key(28).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.EMBER_FEATHERS, null, Clip.start().key(3).arm(-60, -50, 0).other(-60, -50, 0).fp(-0.36f, 0.1f, -0.06f, 0, 30, 0).fpOther(-0.36f, 0.1f, -0.06f, 0, 30, 0).key(6).arm(-92, 40, 10).other(-92, 40, 10).fp(0.3f, 0.24f, -0.44f, -10, -22, -14).fpOther(0.3f, 0.24f, -0.44f, -10, -22, -14).key(9).key(17).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.SHADOW_BIND, null, Clip.start().key(3).arm(-100, 0, 0).other(8, 0, 16).fp(-0.1f, 0.3f, -0.36f, 6, 4, 0).key(6).arm(-50, 0, 0).fp(-0.12f, -0.04f, -0.44f, -34, 4, 0).key(12).key(19).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.GROUND_POUND, null, Clip.start().key(3).arm(-160, 0, 14).other(-160, 0, 14).fp(0.04f, 0.46f, -0.2f, 14, 0, -6).fpOther(0.04f, 0.46f, -0.2f, 14, 0, -6).legs(-30, -30).key(8).arm(-20, 0, 24).other(-20, 0, 24).fp(0.14f, -0.12f, -0.3f, -30, 0, -8).fpOther(0.14f, -0.12f, -0.3f, -30, 0, -8).legs(-10, -10).key(14).key(22).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.SUPERNOVA, null, Clip.start().key(5).arm(-70, -56, 0).other(-70, -56, 0).fp(-0.44f, 0.08f, 0.02f, 6, 36, 6).fpOther(-0.44f, 0.08f, 0.02f, 6, 36, 6).legs(-12, -12).key(14).arm(-72, -58, 0).other(-72, -58, 0).fp(-0.45f, 0.09f, 0.04f, 7, 37, 7).fpOther(-0.45f, 0.09f, 0.04f, 7, 37, 7).key(16).arm(-96, 60, 40).other(-96, 60, 40).fp(0.46f, 0.32f, -0.3f, 0, -28, -26).fpOther(0.46f, 0.32f, -0.3f, 0, -28, -26).legs(14, 14).key(22).key(30).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.QUICK_DODGE, null, Clip.start().key(2).arm(-40, -10, 26).other(-40, -10, 26).legs(26, -18).fp(0.14f, 0.04f, 0.08f, 6, -8, -10).fpOther(0.14f, 0.04f, 0.08f, 6, -8, -10).key(6).key(13).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.STATIC_GAZE, null, Clip.start().key(3).arm(-146, -26, 0).other(20, 0, 14).fp(-0.1f, 0.44f, 0.04f, 26, 12, 20).key(10).key(17).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.FIRE_BREATH, null, Clip.start().key(3).arm(30, 0, 22).other(30, 0, 22).fp(0.14f, -0.24f, 0.14f, 0, 0, -10).fpOther(0.14f, -0.24f, 0.14f, 0, 0, -10).legs(-12, 12).key(6).arm(36, 0, 34).other(36, 0, 34).fp(0.2f, -0.22f, 0.18f, -4, 0, -14).fpOther(0.2f, -0.22f, 0.18f, -4, 0, -14).key(20).key(27).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.BUBBLE_TRAP, null, Clip.start().key(3).arm(-88, 0, 0).other(4, 0, 18).fp(-0.12f, 0.12f, -0.46f, -30, 4, 0).key(9).arm(-130, 0, 0).fp(-0.08f, 0.38f, -0.36f, -40, 4, 0).key(14).key(21).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        register(Abilities.DREAD, null, Clip.start().key(4).arm(-70, -44, 0).other(-70, -44, 0).fp(-0.36f, 0.1f, 0, 10, 26, 0).fpOther(-0.36f, 0.1f, 0, 10, 26, 0).key(7).arm(-130, 34, 34).other(-130, 34, 34).fp(0.3f, 0.42f, -0.26f, 18, -16, -20).fpOther(0.3f, 0.42f, -0.26f, 18, -16, -20).key(16).key(24).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.BATTLE_CRY, null, Clip.start().key(3).arm(-40, 0, 10).other(20, 0, 20).fp(0, 0.02f, 0.1f, 8, 0, 0).key(6).arm(-172, 0, 6).other(24, 0, 30).legs(-14, 14).fp(0, 0.54f, -0.2f, 12, 0, 0).key(9).arm(-164, 0, 6).fp(0, 0.5f, -0.18f, 14, 0, 0).key(12).arm(-172, 0, 6).fp(0, 0.54f, -0.2f, 12, 0, 0).key(18).key(26).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.HEALING_LIGHT, null, Clip.start().key(5).arm(-64, -46, 0).other(-64, -46, 0).fp(-0.42f, 0.1f, -0.1f, 0, 30, 0).fpOther(-0.42f, 0.1f, -0.1f, 0, 30, 0).key(10).arm(-76, 26, 26).other(-76, 26, 26).fp(0.2f, 0.16f, -0.34f, 10, -12, -28).fpOther(0.2f, 0.16f, -0.34f, 10, -12, -28).key(20).key(28).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.DISCHARGE, null, Clip.start().key(3).arm(-50, -50, 0).other(-50, -50, 0).fp(-0.36f, 0, -0.04f, 0, 30, 0).fpOther(-0.36f, 0, -0.04f, 0, 30, 0).legs(-10, -10).key(5).arm(-30, 0, 72).other(-30, 0, 72).fp(0.42f, 0.1f, -0.2f, -10, -14, -30).fpOther(0.42f, 0.1f, -0.2f, -10, -14, -30).legs(10, 10).key(10).key(18).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0));
        register(Abilities.GEYSER, null, Clip.start().key(3).arm(10, 0, 12).other(4, 0, 14).fp(0.06f, -0.22f, 0.04f, -10, 0, 0).key(7).arm(-160, 0, 4).fp(-0.04f, 0.46f, -0.3f, 10, 0, 0).key(13).key(21).arm(0, 0, 0).other(0, 0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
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
        // ---- special suits
        register(Abilities.PISTON_FIST, // left, right, left, right
            Clip.start().key(3).arm(-90, 0, 0).other(-50, -20, 0).legs(-20, 20).fp(-0.12f, 0.2f, -0.5f, -6, 4, 0).fpOther(0, 0.1f, 0.05f, 0, 0, 0).key(6).arm(-50, -20, 0).other(-90, 0, 0).fp(0, 0.1f, 0.05f, 0, 0, 0).fpOther(-0.12f, 0.2f, -0.5f, -6, 4, 0).key(9).arm(-90, 0, 0).other(-50, -20, 0).fp(-0.12f, 0.2f, -0.5f, -6, 4, 0).fpOther(0, 0.1f, 0.05f, 0, 0, 0).loop(3).aims(),
            Clip.start().arm(-90, 0, 0).fp(-0.12f, 0.2f, -0.5f, -6, 4, 0).key(9).arm(0, 0, 0).other(0, 0, 0).legs(0, 0).fp(0, 0, 0, 0, 0, 0).fpOther(0, 0, 0, 0, 0, 0).aims());
        ALL.put(Abilities.MINIGUN, ALL.get(Abilities.SONIC_WAVE));
        ALL.put(Abilities.BARRAGE, ALL.get(Abilities.DRONE));
        ALL.put(Abilities.AIRSTRIKE, ALL.get(Abilities.WAYPOINT));
        ALL.put(Abilities.SONIC_DASH, ALL.get(Abilities.BLAST_ARROW));
        ALL.put(Abilities.HARPOON, ALL.get(Abilities.WHIP_GRAB));
        ALL.put(Abilities.DEPTH_CHARGE, ALL.get(Abilities.FLASHBANG));
        ALL.put(Abilities.TUNNEL_BORE, ALL.get(Abilities.DRILL));
        ALL.put(Abilities.ROCK_BREAKER, ALL.get(Abilities.ORE_SCAN));
        ALL.put(Abilities.RAILGUN, ALL.get(Abilities.REPULSOR_BLAST));
        ALL.put(Abilities.MAGNET_STORM, ALL.get(Abilities.LOW_GRAVITY));
        ALL.put(Abilities.STEAM_BURST, ALL.get(Abilities.SONIC_WAVE));
        ALL.put(Abilities.STOP_CLOCK, ALL.get(Abilities.LOW_GRAVITY));
        ALL.put(Abilities.BLADE_ARMS, ALL.get(Abilities.CLAW_SLASH));
        ALL.put(Abilities.SPIKE_BURST, ALL.get(Abilities.SUPERNOVA));
        ALL.put(Abilities.ACID_SPIT, ALL.get(Abilities.VENOM_SPIT));
        ALL.put(Abilities.CORRODE, ALL.get(Abilities.LASER_EYES));
        ALL.put(Abilities.HAMMER_ARMS, ALL.get(Abilities.GROUND_POUND));
        ALL.put(Abilities.GOO_SHIELD, ALL.get(Abilities.BARRIER));
        ALL.put(Abilities.INFECT, ALL.get(Abilities.WHIP_GRAB));
        ALL.put(Abilities.CALL_SPAWN, ALL.get(Abilities.HEAL_FIELD));
        ALL.put(Abilities.CLEANSE, ALL.get(Abilities.HEALING_LIGHT));
        ALL.put(Abilities.PURGE, ALL.get(Abilities.WHIP_GRAB));
        ALL.put(Abilities.LIGHT_BRIDGE, ALL.get(Abilities.FROST_PATH));
        ALL.put(Abilities.LIGHT_HAMMER, ALL.get(Abilities.GRAVITY_CRUSH));
        ALL.put(Abilities.SHRINK_RAY, ALL.get(Abilities.REPULSOR_BLAST));
        ALL.put(Abilities.GROW_RAY, ALL.get(Abilities.REPULSOR_BLAST));
        ALL.put(Abilities.METAL_PULL, ALL.get(Abilities.BASS_DROP));
        ALL.put(Abilities.SCRAP_SHOT, ALL.get(Abilities.FORCE_PUSH));
        ALL.put(Abilities.VINE_SNARE, ALL.get(Abilities.SHADOW_BIND));
        ALL.put(Abilities.THORN_WALL, ALL.get(Abilities.FISSURE));
        ALL.put(Abilities.SAND_BLAST, ALL.get(Abilities.FLAME_STREAM));
        ALL.put(Abilities.SANDSTORM, ALL.get(Abilities.LOW_GRAVITY));
        ALL.put(Abilities.MIND_BLAST, ALL.get(Abilities.OPTIC_BLAST));
        ALL.put(Abilities.MIND_CONTROL, ALL.get(Abilities.TARGET_SCAN));
        ALL.put(Abilities.TETHER_STEP, ALL.get(Abilities.WHIP_GRAB));
        ALL.put(Abilities.TETHER_ORBIT, ALL.get(Abilities.GEYSER));
        ALL.put(Abilities.ECHO_STRIKE, ALL.get(Abilities.OVERCLOCK));
        ALL.put(Abilities.ECHO_FIELD, ALL.get(Abilities.GRAVITY_CRUSH));
        ALL.put(Abilities.MIRAGE_SWAP, ALL.get(Abilities.WHIP_GRAB));
        ALL.put(Abilities.MIRAGE_MORPH, ALL.get(Abilities.PHOTON_LANCE));
        ALL.put(Abilities.FORGE_BEAM, ALL.get(Abilities.ICE_BEAM));
        ALL.put(Abilities.FORGE_SHATTER, ALL.get(Abilities.GROUND_POUND));
        ALL.put(Abilities.DREAM_SLEEP, ALL.get(Abilities.TIDAL_WAVE));
        ALL.put(Abilities.DREAM_FRIGHT, ALL.get(Abilities.FORCE_PUSH));
        ALL.put(Abilities.BLOOM_BURST, ALL.get(Abilities.HEALING_LIGHT));
        ALL.put(Abilities.BLOOM_DRAIN, ALL.get(Abilities.TELEKINESIS));
        ALL.put(Abilities.NOVA_ORB, ALL.get(Abilities.REPULSOR_BLAST));
        ALL.put(Abilities.NOVA_HALO, ALL.get(Abilities.SUPERNOVA));
        ALL.put(Abilities.CORE_BOLT, ALL.get(Abilities.STAR_SHOT));
        ALL.put(Abilities.STAFF_SLAM, ALL.get(Abilities.FISSURE));
        ALL.put(Abilities.CORE_ORBIT, ALL.get(Abilities.FLAME_AURA));
        ALL.put(Abilities.CONVERGENCE, ALL.get(Abilities.TELEKINESIS));
        ALL.put(Abilities.AXE_THROW, ALL.get(Abilities.SHIELD_THROW));
        ALL.put(Abilities.AXE_STRIKE, ALL.get(Abilities.STARFALL));
        ALL.put(Abilities.AXE_RIDE, ALL.get(Abilities.TELEKINESIS));
        ALL.put(Abilities.HAMMER_THROW, ALL.get(Abilities.SHIELD_THROW));
        ALL.put(Abilities.HAMMER_STRIKE, ALL.get(Abilities.STARFALL));
        ALL.put(Abilities.HALLOW, ALL.get(Abilities.HEALING_LIGHT));
        ALL.put(Abilities.THUNDER_CALL, ALL.get(Abilities.BATTLE_CRY));
        ALL.put(Abilities.HAMMER_TUCK, ALL.get(Abilities.FLAME_AURA));
        ALL.put(Abilities.GODS_MIGHT, ALL.get(Abilities.BATTLE_CRY));
        ALL.put(Abilities.GRAVE_GRIP, ALL.get(Abilities.GRAVITY_CRUSH));
        ALL.put(Abilities.RAISE_DEAD, ALL.get(Abilities.BATTLE_CRY));
        ALL.put(Abilities.BONE_THROW, ALL.get(Abilities.THROWING_STARS));
        ALL.put(Abilities.OSSUARY, ALL.get(Abilities.SUPERNOVA));
        ALL.put(Abilities.BEND_LIGHT, ALL.get(Abilities.FLAME_AURA));
        ALL.put(Abilities.DAZZLE, ALL.get(Abilities.FORCE_PUSH));
        ALL.put(Abilities.FOLLOW_LIGHTS, ALL.get(Abilities.DRONE));
        ALL.put(Abilities.HANG_LIGHT, ALL.get(Abilities.WAYPOINT));
        ALL.put(Abilities.REVEAL, ALL.get(Abilities.HEALING_LIGHT));
        ALL.put(Abilities.BOUNCE_FIRE, ALL.get(Abilities.WEB_SHOT));
        ALL.put(Abilities.SPIN_DISC, ALL.get(Abilities.THROWING_STARS));
        ALL.put(Abilities.CAP_TOSS, ALL.get(Abilities.THROWING_STARS));
        ALL.put(Abilities.WHIRL_UP, ALL.get(Abilities.BATTLE_CRY));
        ALL.put(Abilities.JUMP_CHAIN, ALL.get(Abilities.FLAME_AURA));
        ALL.put(Abilities.GIANT_RUSH, ALL.get(Abilities.SUPERNOVA));
        ALL.put(Abilities.RAINBOW_RUSH, ALL.get(Abilities.BATTLE_CRY));
        ALL.put(Abilities.CLOUD_STEP, ALL.get(Abilities.WAYPOINT));
        ALL.put(Abilities.PRIZE_BOX, ALL.get(Abilities.HEALING_LIGHT));
        ALL.put(Abilities.BIFROST, ALL.get(Abilities.STARFALL));
        ALL.put(Abilities.RAINBOW_ROAD, ALL.get(Abilities.FROST_PATH));
        ALL.put(Abilities.HORN_CALL, ALL.get(Abilities.BATTLE_CRY));
        ALL.put(Abilities.RAVEN_SCOUT, ALL.get(Abilities.DRONE_STRIKE));
        ALL.put(Abilities.RAVEN_HARRY, ALL.get(Abilities.DRONE_STRIKE));
        ALL.put(Abilities.NINE_RINGS, ALL.get(Abilities.THROWING_STARS));
        ALL.put(Abilities.RING_BIND, ALL.get(Abilities.WEB_YANK));
        ALL.put(Abilities.TENDRILS, ALL.get(Abilities.WHIP_GRAB));
        ALL.put(Abilities.DEVOUR, ALL.get(Abilities.WHIP_CRACK));
        ALL.put(Abilities.TITAN_SLAM, ALL.get(Abilities.ORE_SCAN));
        ALL.put(Abilities.PHASE_STRIKE, ALL.get(Abilities.WHIP_CRACK));
        ALL.put(Abilities.EMP_PULSE, ALL.get(Abilities.LOW_GRAVITY));
        ALL.put(Abilities.ERUPTION, ALL.get(Abilities.GRAVITY_CRUSH));
        ALL.put(Abilities.HEAT_WAVE, ALL.get(Abilities.ORE_SCAN));
        ALL.put(Abilities.SKY_STRIKE, ALL.get(Abilities.ARROW_RAIN));
        ALL.put(Abilities.BOLT_RIDE, ALL.get(Abilities.BLAST_ARROW));
        ALL.put(Abilities.CRYSTAL_SPIKES, ALL.get(Abilities.ORE_SCAN));
        ALL.put(Abilities.CRYSTAL_PRISON, ALL.get(Abilities.GRAVITY_CRUSH));
        ALL.put(Abilities.LEG_FLURRY, ALL.get(Abilities.DRONE));
        ALL.put(Abilities.WEB_TRAP, ALL.get(Abilities.FLASHBANG));
        ALL.put(Abilities.BLADE_STORM, ALL.get(Abilities.DRONE));
        ALL.put(Abilities.COUNTER, ALL.get(Abilities.BARRIER));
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

    public static void clear() { TRACKS.clear(); FLAPS.clear(); }

    public static void tick(Minecraft mc) {
        TRACKS.entrySet().removeIf(e -> !(mc.level.getEntity(e.getKey()) instanceof Player p) || !e.getValue()[0].busy(p.tickCount) && !e.getValue()[1].busy(p.tickCount));
    }

    /** What this arm is holding down right now, or null, and for how many ticks. */
    public static Ability held(Player p, Side side) {
        Track[] t = TRACKS.get(p.getId());
        return t == null ? null : t[side.ordinal()].hold;
    }

    public static int heldFor(Player p, Side side) {
        Track[] t = TRACKS.get(p.getId());
        return t == null ? 0 : p.tickCount - t[side.ordinal()].holdFrom;
    }

    private static final Map<Integer, Integer> FLAPS = new HashMap<>();
    public static void flap(Player p) { FLAPS.put(p.getId(), p.tickCount); }

    /** 0 to 1 and back over a wing beat. */
    public static float flapping(Player p, float time) {
        Integer from = FLAPS.get(p.getId());
        float t = from == null ? 99 : time - from;
        return t < 0 || t > 9 ? 0 : Mth.sin(t / 9 * Mth.PI);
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
        if (dev.herovr.client.Grip.clinging(p)) { // hand over hand
            double at = p.getPosition(time - p.tickCount).y * 3.4;
            for (Side side : Side.values()) {
                float s = (float) Math.sin(at + side.ordinal() * Math.PI);
                turn(arm(m, side), side, -150 - 22 * s, -8, 0, 0.95f, 0, 0);
                (side == Side.LEFT ? m.leftLeg : m.rightLeg).xRot = rad(-28 + 24 * s);
            }
            any = true;
        }
        Loadout l = Loadout.of(p);
        if (l.isOn(Abilities.COMET_FLIGHT) && !p.onGround() && !p.isInWater()) {
            boolean fast = Math.abs(p.getX() - p.xo) + Math.abs(p.getY() - p.yo) + Math.abs(p.getZ() - p.zo) > 0.5;
            float s = Mth.sin(time * 0.1f);
            Side lead = Side.of(p.getMainArm());
            if (fast) { // one fist ahead
                turn(arm(m, lead), lead, -176, 0, 2 + s, 0.95f, 0, 0);
                turn(arm(m, lead.opposite()), lead.opposite(), 8, 0, 8 + s, 0.95f, 0, 0);
            } else for (Side side : Side.values()) turn(arm(m, side), side, 4 + 3 * s, 0, 22 + 4 * s, 0.8f, 0, 0);
            m.leftLeg.xRot = rad(fast ? 4 + 2 * s : 12 + 4 * s);
            m.rightLeg.xRot = rad(fast ? -2 - 2 * s : -4 - 3 * s);
            any = true;
        }
        if (l.isOn(Abilities.HOVERBOARD) && !p.isInWater() && !p.isPassenger()) { // knees bent, arms out for balance
            float s = Mth.sin(time * 0.12f), fast = (float) Math.min(1, Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 1.6);
            for (Side side : Side.values()) turn(arm(m, side), side, 6 + 16 * fast + 3 * s, 0, 30 + 16 * fast + (side == Side.LEFT ? 4 : -4) * s, 0.8f, 0, 0);
            m.leftLeg.xRot = rad(-26 - 6 * fast);
            m.rightLeg.xRot = rad(24 + 6 * fast);
            m.leftLeg.zRot = rad(-6);
            m.rightLeg.zRot = rad(6);
            any = true;
        }
        if (l.isOn(Abilities.JET_FLIGHT) && !p.onGround() && !p.isInWater()) { // arms down and out for balance, legs trailing
            float s = Mth.sin(time * 0.35f);
            for (Side side : Side.values()) turn(arm(m, side), side, 14 + 3 * s, 0, 26 + 3 * s, 0.85f, 0, 0);
            m.leftLeg.xRot = rad(16 + 3 * s);
            m.rightLeg.xRot = rad(6 - 3 * s);
            any = true;
        }
        if (l.isOn(Abilities.HELPER_ARMS) && !p.onGround() && p.horizontalCollision) { // carried: your own arms have nothing to do
            for (Side side : Side.values()) turn(arm(m, side), side, -34, -34, 0, 0.85f, 0, 0);
            any = true;
        }
        if (l.isOn(Abilities.BLAZE_GLIDE) && !p.onGround() && !p.isInWater()) {
            float beat = flapping(p, time);
            for (Side side : Side.values()) turn(arm(m, side), side, 10 + 20 * beat, 0, 78 - 50 * beat, 0.85f, 0, 0);
            m.leftLeg.xRot = rad(6 + 3 * Mth.sin(time * 0.1f));
            m.rightLeg.xRot = rad(2 - 3 * Mth.sin(time * 0.1f));
            any = true;
        }
        if (l.isOn(Abilities.SUPER_SPEED) && p.onGround() && Math.abs(p.getX() - p.xo) + Math.abs(p.getZ() - p.zo) > 0.35) { // arms swept back
            for (Side side : Side.values()) turn(arm(m, side), side, 48 + 6 * Mth.sin(time * 1.6f + side.ordinal() * 3), 0, 14, 0.85f, 0, 0);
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
        if (own == null && dev.herovr.client.Grip.clinging(p)) {
            float s = (float) Math.sin(p.getPosition(partial).y * 3.4 + side.ordinal() * Math.PI);
            out[0] -= 0.08f; out[1] += 0.3f + 0.14f * s; out[2] -= 0.28f + 0.06f * s; out[3] += 14 - 8 * s;
        }
        if (side == Side.LEFT) { out[0] = -out[0]; out[4] = -out[4]; out[5] = -out[5]; }
        return out;
    }

    private static void add(float[] out, Now n, int from) { for (int i = 0; i < 6; i++) out[i] += n.pose[from + i] * n.weight; }

    /** Poses are only for people without tracked arms. */
    public static boolean applies(Player p) { return !VR.isVR(p); }
}
