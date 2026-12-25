package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** VR things only your own client can do: controller buttons, rumble, turning you, drawing on your hands. Safe without Vivecraft. */
public final class VRClient {
    private VRClient() {}

    private static VRClientBridge bridge;
    private static boolean broken;

    private static boolean ok() { return bridge != null && VR.available() && !broken; }

    private static void fail(Throwable t) {
        if (!broken) HeroVR.LOG.error("Vivecraft didn't work as expected; VR controls are off", t);
        broken = true;
    }

    /** Hooks up the controller buttons. Has to happen while mods load. */
    public static void init() {
        if (!VR.available()) return;
        try {
            // the older one is compiled separately (src/legacy), so by name
            bridge = VR.modern() ? new ModernClientBridge()
                : (VRClientBridge) Class.forName("dev.herovr.vr.legacy.LegacyClientBridge").getConstructor().newInstance();
            bridge.register();
            HeroVR.LOG.info("Connected to Vivecraft ({})", bridge.getClass().getSimpleName());
        } catch (Throwable t) { fail(t); }
    }

    private static final boolean TEST = Boolean.getBoolean("herovr.vrtest");
    private static Vec3 testShift = Vec3.ZERO;

    static void tick() {
        if (!ok()) return;
        try {
            bridge.tick();
            if (TEST) test();
        } catch (Throwable t) { fail(t); }
    }

    /** Only for the in-game check, which has no hands: U = both triggers, I = right hand 10 cm to the right. */
    private static void test() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        long w = mc.getWindow().getWindow();
        if (!bridge.active() || mc.screen != null) return;
        bridge.testPress(com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 85));
        testShift = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 73) ? new Vec3(-0.1, 0, 0) : Vec3.ZERO;
    }

    private static Aim shifted(Aim a, Side side) {
        return a == null || side == Side.LEFT || testShift == Vec3.ZERO ? a : new Aim(a.pos().add(testShift), a.dir());
    }

    /** Are you in VR right now? */
    public static boolean active() {
        if (!ok()) return false;
        try { return bridge.active(); } catch (Throwable t) { fail(t); return false; }
    }

    /** Seated VR has no hand-tracked buttons, so it plays with the keys and mouse like a flat screen. */
    public static boolean standing() {
        if (!active()) return false;
        try { return !bridge.seated(); } catch (Throwable t) { fail(t); return false; }
    }

    /** Your hand this tick, or null when not in VR. */
    @Nullable
    public static Aim hand(Side side) {
        if (!active()) return null;
        try { return shifted(bridge.hand(side, false), side); } catch (Throwable t) { fail(t); return null; }
    }

    /** Your hand this frame (smooth), or null when not in VR. */
    @Nullable
    public static Aim renderHand(Side side) {
        if (!active()) return null;
        try { return shifted(bridge.hand(side, true), side); } catch (Throwable t) { fail(t); return null; }
    }

    @Nullable
    public static Aim head() {
        if (!active()) return null;
        try { return bridge.head(); } catch (Throwable t) { fail(t); return null; }
    }

    /** How your hand has moved over the last few ticks (not counting your body moving), in blocks per tick. */
    public static Vec3 handVelocity(Side side) {
        if (!active()) return Vec3.ZERO;
        try { return bridge.velocity(side); } catch (Throwable t) { fail(t); return Vec3.ZERO; }
    }

    public static float worldScale() {
        if (!active()) return 1;
        try { return bridge.worldScale(); } catch (Throwable t) { fail(t); return 1; }
    }

    public static void rumble(Side side, float seconds, float strength) {
        if (!active() || !HeroConfig.HAPTICS.get()) return;
        try { bridge.rumble(side, seconds, strength); } catch (Throwable t) { fail(t); }
    }

    /** Turns you in the world, in degrees (positive = to the right). Vivecraft smooths it between ticks. */
    public static void turn(float degrees) {
        if (!active()) return;
        try { bridge.turn(degrees); } catch (Throwable t) { fail(t); }
    }

    /** Is this picture being drawn from your own eyes? (Mirrors and cameras aren't.) */
    public static boolean ownEyes() {
        if (!active()) return false;
        try { return bridge.ownEyes(); } catch (Throwable t) { fail(t); return false; }
    }

    /** Moves the pose to a hand, with -Z pointing where it points. */
    public static void toHand(Side side, PoseStack pose) {
        try { bridge.toHand(side, pose); } catch (Throwable t) { fail(t); }
    }
}
