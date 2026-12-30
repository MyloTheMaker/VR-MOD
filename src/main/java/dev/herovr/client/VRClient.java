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

    static final boolean TEST = Boolean.getBoolean("herovr.vrtest");
    private static Vec3 testShift = Vec3.ZERO, testMove = Vec3.ZERO;

    /** Only while checking: what the moves see. */
    static void trace(String what) { if (TEST) HeroVR.LOG.info("trace {}", what); }

    static void tick() {
        if (!ok()) return;
        try {
            bridge.tick();
            if (TEST) test();
        } catch (Throwable t) { fail(t); }
    }

    /** Only for the in-game check, which has no hands: U = both triggers, I = right hand 10 cm to the right, [ = right hand moving down fast, ] = forwards, apostrophe = right arm hanging down (it is held out otherwise). */
    private static void test() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        long w = mc.getWindow().getWindow();
        if (!bridge.active() || mc.screen != null) return;
        bridge.testPress(com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 85));
        testMove = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 91) ? new Vec3(0, -0.2, 0) : com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 93) ? bridge.hand(Side.RIGHT, false).dir().scale(0.2) : Vec3.ZERO;
        testDown = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 39);
        testShift = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 73) ? new Vec3(-0.1, 0, 0) : Vec3.ZERO;
    }

    private static String join = System.getProperty("herovr.join");

    /** Also only for the check: joins a server from the title screen. (Starting right into one makes Vivecraft 1.1.14 crash by itself.) */
    static void joinForTest(net.minecraft.client.Minecraft mc) {
        if (join == null || mc.getOverlay() != null || !(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen)) return;
        String to = join;
        join = null;
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(mc.screen, mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(to),
            new net.minecraft.client.multiplayer.ServerData("test", to, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null);
    }

    private static boolean testDown;

    private static Aim shifted(Aim a, Side side) {
        if (testDown && a != null && side == Side.RIGHT) {
            Aim h = bridge.head();
            Vec3 f = new Vec3(h.dir().x, 0, h.dir().z).normalize();
            return new Aim(h.pos().add(-f.z * 0.2, -0.85, f.x * 0.2), new Vec3(0, -1, 0));
        }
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
        if (TEST && side == Side.RIGHT && testMove != Vec3.ZERO) return testMove;
        try { return bridge.velocity(side); } catch (Throwable t) { fail(t); return Vec3.ZERO; }
    }

    /** Fills in, by side, what is pressed: 1 = trigger, 2 = grip, 3 = both, 0 = neither or no way to tell. */
    static void buttons(int[] out) {
        out[0] = out[1] = 0;
        if (!active()) return;
        try {
            bridge.pressed(origin -> {
                var b = PhysicalButtons.of(origin);
                if (b != null) out[b.side().ordinal()] |= b.kind() == PhysicalButtons.Kind.GRIP ? 2 : b.kind() == PhysicalButtons.Kind.TRIGGER ? 1 : 0;
            });
        } catch (Throwable t) {
            if (!noButtons) HeroVR.LOG.error("Can't tell the trigger and the grip apart; both shoot", t);
            noButtons = true;
            out[0] = out[1] = 0;
        }
    }

    private static boolean noButtons;

    private static Vec3 feetLast = Vec3.ZERO, feetNow = Vec3.ZERO;

    static void tickEnd() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        if (p == null) return;
        feetLast = feetNow;
        feetNow = p.position();
        if (feetLast.distanceToSqr(feetNow) > 64) feetLast = feetNow;
    }

    /** Where you stand this frame. Don't ask the player while drawing in VR: Vivecraft moves it up to the eye it's drawing. */
    public static Vec3 feet(net.minecraft.client.player.LocalPlayer p, float partial) { return active() ? feetLast.lerp(feetNow, partial) : p.getPosition(partial); }

    public static float worldScale() {
        if (!active()) return 1;
        try { return bridge.worldScale(); } catch (Throwable t) { fail(t); return 1; }
    }

    public static void rumble(Side side, float seconds, float strength) {
        if (!active()) { dev.herovr.client.wii.Wii.rumble(side, seconds, strength); return; }
        if (!HeroConfig.HAPTICS.get()) return;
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
