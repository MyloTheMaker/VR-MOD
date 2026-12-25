package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import dev.herovr.vr.VivecraftClientBridge;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** VR things only your own client can do: controller buttons, rumble, turning you, drawing on your hands. Safe without Vivecraft. */
public final class VRClient {
    private VRClient() {}

    private static boolean broken;

    private static boolean ok() { return VR.available() && !broken; }

    private static void fail(Throwable t) {
        if (!broken) HeroVR.LOG.error("Vivecraft's client API didn't work as expected; VR controls are off", t);
        broken = true;
    }

    /** Hooks up the controller buttons. Has to happen while mods load. */
    public static void init() {
        if (!ok()) return;
        try { VivecraftClientBridge.register(); } catch (Throwable t) { fail(t); }
    }

    /** Are you in VR right now? */
    public static boolean active() {
        if (!ok()) return false;
        try { return VivecraftClientBridge.active(); } catch (Throwable t) { fail(t); return false; }
    }

    /** Seated VR has no hand-tracked buttons, so it plays with the keys and mouse like a flat screen. */
    public static boolean standing() {
        if (!active()) return false;
        try { return !VivecraftClientBridge.seated(); } catch (Throwable t) { fail(t); return false; }
    }

    /** Your hand this tick, or null when not in VR. */
    @Nullable
    public static Aim hand(Side side) {
        if (!active()) return null;
        try { return VivecraftClientBridge.hand(side, false); } catch (Throwable t) { fail(t); return null; }
    }

    /** Your hand this frame (smooth), or null when not in VR. */
    @Nullable
    public static Aim renderHand(Side side) {
        if (!active()) return null;
        try { return VivecraftClientBridge.hand(side, true); } catch (Throwable t) { fail(t); return null; }
    }

    @Nullable
    public static Aim head() {
        if (!active()) return null;
        try { return VivecraftClientBridge.head(); } catch (Throwable t) { fail(t); return null; }
    }

    /** How your hand has moved over the last few ticks (not counting your body moving), in blocks per tick. */
    public static Vec3 handVelocity(Side side) {
        if (!active()) return Vec3.ZERO;
        try { return VivecraftClientBridge.velocity(side); } catch (Throwable t) { fail(t); return Vec3.ZERO; }
    }

    public static float worldScale() {
        if (!active()) return 1;
        try { return VivecraftClientBridge.worldScale(); } catch (Throwable t) { fail(t); return 1; }
    }

    public static void rumble(Side side, float seconds, float strength) {
        if (!active() || !HeroConfig.HAPTICS.get()) return;
        try { VivecraftClientBridge.rumble(side, seconds, strength); } catch (Throwable t) { fail(t); }
    }

    /** Turns you in the world, in degrees (positive = to the right). Vivecraft smooths it between ticks. */
    public static void turn(float degrees) {
        if (!active()) return;
        try { VivecraftClientBridge.turn(degrees); } catch (Throwable t) { fail(t); }
    }

    /** Is this picture being drawn from your own eyes? (Mirrors and cameras aren't.) */
    public static boolean ownEyes() {
        if (!active()) return false;
        try { return VivecraftClientBridge.ownEyes(); } catch (Throwable t) { fail(t); return false; }
    }

    /** Moves the pose to a hand, with -Z pointing where it points. */
    public static void toHand(Side side, PoseStack pose) {
        try { VivecraftClientBridge.toHand(side, pose); } catch (Throwable t) { fail(t); }
    }
}
