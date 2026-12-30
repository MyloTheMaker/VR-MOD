package dev.herovr;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings (config/herovr-client.toml, or Mods > HeroVR > Config in game). */
public final class HeroConfig {
    private HeroConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue SWING_MOMENTUM = B
        .comment("How much speed swinging gives. 1 = default, 0 = plain rope.")
        .defineInRange("swingMomentum", 1.0, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue SWING_MAX_SPEED = B
        .comment("Top swing speed in blocks per tick (1 = 20 blocks a second).")
        .defineInRange("swingMaxSpeed", 3.4, 1.0, 5.0);
    public static final ModConfigSpec.DoubleValue SWING_TURN = B
        .comment("On a flat screen: how much your view turns with the curve of a swing. 0 = off.")
        .defineInRange("swingTurn", 0.5, 0.0, 0.9);
    public static final ModConfigSpec.DoubleValue VR_SWING_TURN = B
        .comment("In VR: how much you are turned with the curve of a swing. Set to 0 if it makes you queasy.")
        .defineInRange("vrSwingTurn", 0.5, 0.0, 0.9);
    public static final ModConfigSpec.DoubleValue CAMERA_LEAN = B
        .comment("On a flat screen: how far the camera leans into a swing. 0 = off. (Never used in VR.)")
        .defineInRange("cameraLean", 1.0, 0.0, 2.0);
    public static final ModConfigSpec.BooleanValue AIM_ASSIST = B
        .comment("Webs find a good anchor above your aim when you miss.")
        .define("webAimAssist", true);
    public static final ModConfigSpec.BooleanValue VR_PULL = B
        .comment("In VR: a web only holds you, and you pull your arm back to launch yourself. Off = webs pull you in by themselves.")
        .define("vrPullToLaunch", true);
    public static final ModConfigSpec.DoubleValue VR_PULL_DISTANCE = B
        .comment("How far you pull your arm back to launch, in blocks (0.2 = about 20 cm).")
        .defineInRange("vrPullDistance", 0.2, 0.05, 0.6);
    public static final ModConfigSpec.DoubleValue REPULSOR_LAUNCH = B
        .comment("How hard a repulsor blast throws you the other way. 0 = off.")
        .defineInRange("repulsorLaunch", 1.0, 0.0, 2.0);
    public static final ModConfigSpec.BooleanValue MOUSE_POWERS = B
        .comment("On a flat screen: with an empty main hand and powers on, left/right mouse fire the left/right wrist.")
        .define("mousePowers", true);
    public static final ModConfigSpec.BooleanValue HAPTICS = B
        .comment("Controller rumble in VR.")
        .define("haptics", true);

    public static final ModConfigSpec.BooleanValue VR_TILT = B
        .comment("In VR: your whole view leans towards the web while you swing. Can make you queasy, so it's off by default.")
        .define("vrSwingTilt", false);
    public static final ModConfigSpec.DoubleValue VR_TILT_AMOUNT = B
        .comment("In VR: how far the view may lean, in degrees.")
        .defineInRange("vrSwingTiltAmount", 25.0, 5.0, 60.0);
    public static final ModConfigSpec.BooleanValue FLIPPING = B
        .comment("With enough speed a swing takes you over the top, upside down. In VR and on a flat screen. Off by default.")
        .define("swingFlips", false);
    public static final ModConfigSpec.BooleanValue VR_GRIP = B
        .comment("In VR, with a web shooter on: the grip holds webs and walls. Off = it fires the second power, like with other gear.")
        .define("vrGripGrabs", true);

    public static final ModConfigSpec.BooleanValue VR_MOTIONS = B
        .comment("In VR: powers that aren't aimed want a real move with the button held, like a punch, a slam or a pull. Off = the button is enough.")
        .define("vrMotions", true);

    public static final ModConfigSpec.BooleanValue WORDS = B
        .comment("Hits are written out like in a comic.")
        .define("hitWords", true);
    public static final ModConfigSpec.BooleanValue TRAILS = B
        .comment("Streaks of light behind fast heroes, and a boom when they get really fast.")
        .define("speedTrails", true);
    public static final ModConfigSpec.DoubleValue SHAKE = B
        .comment("On a flat screen: how much the camera shakes with big hits. 0 = off. (Never used in VR.)")
        .defineInRange("cameraShake", 1.0, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue HOLO_SIZE = B
        .comment("How big the radar and the 3D map are.")
        .defineInRange("hologramSize", 1.0, 0.6, 1.6);

    public static final ModConfigSpec.BooleanValue HAMMER_ARMOR = B
        .comment("Mjolnir's armor comes by itself when the hammer comes to you. Off = you keep what you wear, and call the armor from the ability wheel when you want it.")
        .define("hammerArmor", true);

    public static final ModConfigSpec.BooleanValue WII = B
        .comment("Controllers (Wii Remotes, Joy-Cons, gamepads...) are used without a headset, and connect by themselves again. Switched on by the controllers page.")
        .define("wiiRemotes", false);
    public static final ModConfigSpec.BooleanValue WII_MOTIONS = B
        .comment("With Wii Remotes and Joy-Cons: powers that aren't aimed want a real move with the button held, like a punch, a slam or a pull. Off = the button is enough.")
        .define("wiiMotions", true);
    public static final ModConfigSpec.DoubleValue WII_TURN = B
        .comment("With controllers: how fast your view turns.")
        .defineInRange("wiiTurn", 1.0, 0.3, 2.5);
    public static final ModConfigSpec.BooleanValue PAD_TILT = B
        .comment("Two-handed controllers with motion (PlayStation 4 and 5, Switch Pro): tilting it moves your view as well, for aiming.")
        .define("padTilt", false);
    public static final ModConfigSpec.BooleanValue RGB = B
        .comment("Your RGB keyboard glows with your gear. Needs OpenRGB with its SDK Server started, or Razer Synapse.")
        .define("rgbKeyboard", false);

    public static final ModConfigSpec SPEC = B.build();

    // ---- the server's say (world/serverconfig/herovr-server.toml)
    private static final ModConfigSpec.Builder S = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ALLOW_SKIN_UPLOADS = S
        .comment("Players may use their own picture files as super suit skins. Off = only the built-in ones and other accounts' skins.")
        .define("allowSkinUploads", true);
    public static final ModConfigSpec.BooleanValue WILD_SYMBIOTES = S
        .comment("At night a monster near a player sometimes catches a symbiote, and now and then a meteor brings some. Meteors break nothing.")
        .define("wildSymbiotes", true);
    public static final ModConfigSpec.BooleanValue WILD_HAMMER = S
        .comment("A thunderstorm can bring Mjolnir down somewhere near a player, if nobody has it yet. Only players tagged worthy (/tag Name add worthy) can lift or call it.")
        .define("wildHammer", true);
    public static final ModConfigSpec SERVER_SPEC = S.build();
}
