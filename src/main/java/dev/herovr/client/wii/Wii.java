package dev.herovr.client.wii;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.client.Beams;
import dev.herovr.client.VRClient;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Controllers for playing without a headset: which are there, which hand each is, and where those hands point. One Wii Remote
 * or Joy-Con is your main hand, two are one for each. What their buttons do is in {@link WiiInput}, and in {@link PadInput} for
 * those that take both hands.
 */
public final class Wii {
    private Wii() {}

    /** In the order they came. */
    private static final List<Held> ALL = new CopyOnWriteArrayList<>();
    private static volatile String status = "idle";
    private static volatile boolean pairing, looking;
    private static long lookAt;
    /** Two remotes, but the other way round. */
    private static boolean swapped;
    private static boolean fake;

    public static List<Held> all() { return ALL; }
    /** For the screen: the end of a language key. */
    static String status() { return status; }
    static boolean pairing() { return pairing; }
    private static boolean windows() { return Util.getPlatform() == Util.OS.WINDOWS; }
    static boolean possible() { return windows() || Util.getPlatform() == Util.OS.LINUX; }

    // ---------------------------------------------------------------- finding them

    /** Paths somebody is trying to talk to, and when to try one again. */
    private static final java.util.Set<String> BUSY = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Map<String, Long> LATER = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, Kinds.Found> WHAT = new java.util.concurrent.ConcurrentHashMap<>();
    /** The page is open: look for everything. */
    static long pageAt;

    /** Is this kind being read directly right now? */
    static boolean direct(int vendor, int product) {
        for (Held h : ALL) { Kinds.Found f = WHAT.get(h.id()); if (f != null && f.vendor() == vendor && f.product() == product) return true; }
        return false;
    }

    /** Every tick, in menus too. */
    public static void tick() {
        boolean before = !ALL.isEmpty();
        if (ALL.removeIf(r -> !r.open())) { lights(); if (status.equals("connected")) status = "lost"; }
        if (before && ALL.isEmpty()) WiiInput.release();
        test();
        long t = Util.getMillis();
        boolean page = t - pageAt < 500, on = HeroConfig.WII.get() || pairing || page;
        PadInput.look(page);
        if (t % 1000 < 60) lights(); // your gear may have another color by now
        if (!possible() || looking || !on || ALL.size() >= 5 || t < lookAt) return;
        lookAt = t + 2500;
        looking = true;
        Thread x = new Thread(() -> { try { look(); } catch (Throwable e) { trouble(e); } finally { looking = false; } }, "HeroVR looking for controllers");
        x.setDaemon(true);
        x.start();
    }

    private static boolean told;

    private static void trouble(Throwable e) {
        if (!told) HeroVR.LOG.error("Can't look for controllers", e);
        told = true;
        status = "error";
    }

    private static void look() throws Exception {
        for (Kinds.Found f : windows() ? Windows.list() : Linux.list()) {
            String at = f.path();
            if (ALL.stream().anyMatch(r -> r.id().equals(at)) || LATER.getOrDefault(at, 0L) > Util.getMillis() || !BUSY.add(at)) continue;
            Thread x = new Thread(() -> {
                try {
                    Link l;
                    try { l = windows() ? new Windows.Hid(at, f.usb()) : new Linux.Hid(at, f.usb()); } catch (Exception e) {
                        if (!windows() && !Files.canUse(at)) status = "denied";
                        return;
                    }
                    Held h = Kinds.of(f, l);
                    if (h == null) { l.close(); return; }
                    WHAT.put(at, f);
                    if (add(h)) HeroVR.LOG.info("Controller: {} ({})", h.name(), at);
                } catch (InterruptedException ignored) {} finally { LATER.put(at, Util.getMillis() + (pairing ? 1000 : 5000)); BUSY.remove(at); }
            }, "HeroVR greeting a controller");
            x.setDaemon(true);
            x.start();
        }
    }

    private static final class Files { static boolean canUse(String p) { return java.nio.file.Files.isWritable(java.nio.file.Path.of(p)); } }

    /** Waits until it has answered: Windows keeps showing ones that are switched off. */
    static boolean add(Held r) throws InterruptedException {
        r.start();
        for (int i = 0; i < 80 && r.open() && !r.ready(); i++) Thread.sleep(100);
        if (!r.ready()) { r.close(); return false; }
        ALL.add(r);
        lights();
        r.rumble(0.25f);
        status = "connected";
        HeroConfig.WII.set(true); // from now on they connect by themselves
        return true;
    }

    /** Which light is on says which hand it is. */
    private static void lights() {
        LocalPlayer p = Minecraft.getInstance().player;
        for (Held r : ALL) {
            Side s = r.hand() ? side(r) : Side.RIGHT;
            r.paired = r.hand() && remote(s.opposite()) != null;
            r.lights(s == Side.RIGHT ? 1 : 2, p == null ? 0x2B8FB0 : dev.herovr.client.rgb.Lights.color(dev.herovr.gear.Loadout.of(p)));
        }
    }

    /** Looks for remotes in pairing mode for about half a minute. */
    static void pair() {
        if (pairing || !possible()) return;
        pairing = true;
        status = "searching";
        if (windows()) Windows.TRIED.clear();
        Thread x = new Thread(() -> {
            try {
                for (int i = 0, had = ALL.size(); i < 6 && ALL.size() <= had; i++) {
                    int n = windows() ? Windows.pair(s -> status = s) : Linux.pair(s -> status = s);
                    if (status.equals("no_bluetooth")) return;
                    LATER.clear();
                    // it takes the system some seconds to set a new one up
                    for (int k = 0; n > 0 && k < 40 && ALL.size() <= had; k++) { lookAt = 0; LATER.clear(); Thread.sleep(500); }
                }
                if (status.equals("searching") || status.equals("found")) status = "nothing";
            } catch (Throwable e) { trouble(e); } finally { pairing = false; }
        }, "HeroVR pairing Wii Remotes");
        x.setDaemon(true);
        x.start();
    }

    static boolean canSwap() { List<Held> l = hands(); return l.size() == 2 && l.stream().allMatch(h -> h.made() == null); }
    static void swap() { swapped = !swapped; lights(); }
    /** Stops using any of them until the page is opened again. */
    static void off() {
        HeroConfig.WII.set(false);
        ALL.forEach(Held::close);
        status = "off";
    }

    /** Only for the in-game check: made-up remotes that do what a file says. */
    private static void test() {
        String file = System.getProperty("herovr.wiitest");
        if (file == null || fake) return;
        fake = true;
        new Thread(() -> { try { boolean one = file.contains("one"); if (file.contains("pad")) { add(new Remote(new FakeRemote(file, "right", false, false, FakeRemote.WIIU))); return; } add(new Remote(new FakeRemote(file, "right", true, one))); if (!one) add(new Remote(new FakeRemote(file, "left"))); } catch (InterruptedException ignored) {} }).start();
    }

    // ---------------------------------------------------------------- your hands

    private static Side main() { LocalPlayer p = Minecraft.getInstance().player; return p == null ? Side.RIGHT : Side.of(p.getMainArm()); }

    private static List<Held> hands() { List<Held> l = new ArrayList<>(); for (Held h : ALL) if (h.hand()) l.add(h); return l; }

    /** A Joy-Con is the hand it's made for, and then the other one is the other. */
    public static Side side(Held r) {
        if (r.made() != null) return r.made();
        List<Held> hands = hands();
        for (Held h : hands) if (h != r && h.made() != null) return h.made().opposite();
        int i = hands.indexOf(r);
        return (i <= 0) != (swapped && hands.size() > 1) ? main() : main().opposite();
    }

    static Held remote(Side side) { for (Held r : ALL) if (r.hand() && side(r) == side) return r; return null; }

    /** Are you playing with hands that point, right now? In VR your headset's own count. */
    public static boolean playing() { return !VRClient.active() && ALL.stream().anyMatch(Held::hand); }
    public static boolean has(Side side) { return playing() && remote(side) != null; }

    /** Is there one for both hands, like a gamepad? */
    public static boolean pads() { return !VRClient.active() && PadInput.any(); }

    /** How it is held, or null. */
    public static Remote.State state(Side side) { Held r = playing() ? remote(side) : null; return r == null ? null : r.now(); }

    /** Which way it points in the world: straight ahead is the middle of your screen. */
    public static Vec3 dir(LocalPlayer p, Side side, float partial) {
        Remote.State s = state(side);
        if (s == null) return null;
        return Vec3.directionFromRotation((float) Mth.clamp(p.getViewXRot(partial) - s.pitch(), -89.9, 89.9), p.getViewYRot(partial) + s.yaw());
    }

    /** Your hand: it goes where a hand would that holds a remote like that. */
    public static Aim hand(LocalPlayer p, Side side, float partial) {
        Vec3 d = dir(p, side, partial);
        if (d == null) return null;
        double s = p.getScale();
        Vec3 right = Vec3.directionFromRotation(0, p.getViewYRot(partial) + 90);
        return new Aim(p.getEyePosition(partial).add(right.scale(side == Side.RIGHT ? 0.28 * s : -0.28 * s)).add(0, -0.36 * s, 0).add(d.scale(0.45 * s)), d);
    }

    /** What this hand points at, seen from your eyes, like a crosshair. */
    public static Vec3 target(LocalPlayer p, Side side, float partial) {
        Vec3 eye = p.getEyePosition(partial), to = eye.add(dir(p, side, partial).scale(64));
        var block = p.level().clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        var who = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, block.getLocation(), p.getBoundingBox().expandTowards(to.subtract(eye)).inflate(1), e -> !e.isSpectator() && e.isPickable(), eye.distanceToSqr(block.getLocation()));
        return who != null ? who.getLocation() : block.getLocation();
    }

    /** From the hand to what it points at. */
    public static Aim aim(LocalPlayer p, Side side) {
        Aim h = hand(p, side, 1);
        if (h == null) return null;
        Vec3 to = target(p, side, 1);
        return to.distanceTo(p.getEyePosition()) < 2 ? new Aim(p.getEyePosition(), h.dir()) : new Aim(h.pos(), to.subtract(h.pos()).normalize());
    }

    /** How fast this hand goes, in blocks a tick. */
    public static Vec3 velocity(LocalPlayer p, Side side) {
        Remote.State s = state(side);
        if (s == null) return Vec3.ZERO;
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot()), r = Vec3.directionFromRotation(0, p.getYRot() + 90);
        return r.scale(s.right()).add(0, s.up(), 0).add(f.scale(s.ahead())).scale(1 / 20.0);
    }

    public static void rumble(Side side, float seconds, float strength) {
        if (ALL.isEmpty() || VRClient.active() || !HeroConfig.HAPTICS.get() || strength <= 0.3f) return; // they only know on and off, so not for the faint ones
        float s = Math.max(0.06f, seconds);
        Held r = playing() ? remote(side) : null;
        if (r == null) for (Held h : ALL) if (h.hand()) { r = h; break; }
        if (r != null) r.rumble(s);
        for (Held h : ALL) if (h.pad() != null) h.rumble(s);
    }

    /** For the arms on your screen: yaw, pitch and roll in degrees. */
    public static float[] arm(Side side) {
        Remote.State s = state(side);
        return s == null ? null : new float[]{Mth.clamp(s.yaw(), -50, 50), Mth.clamp(s.pitch(), -45, 60), Mth.clamp(s.roll(), -90, 90)};
    }

    /** A dot where each hand points. */
    public static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, LocalPlayer p, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!playing() || mc.options.hideGui || mc.screen != null || !mc.options.getCameraType().isFirstPerson()) return;
        for (Side side : Side.values()) {
            if (!has(side)) continue;
            Vec3 eye = camera.getPosition(), to = target(p, side, partial);
            double far = Math.max(0.6, Math.min(24, to.distanceTo(eye)) * 0.94);
            Vec3 d = dir(p, side, partial), at = eye.add(d.scale(far)), r = d.cross(new Vec3(0, 1, 0)), u;
            r = r.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getViewYRot(partial) + 90) : r.normalize();
            u = r.cross(d);
            int c = dev.herovr.gear.GearItem.glow(dev.herovr.gear.Loadout.of(p), dev.herovr.gear.GearSlot.wrist(side), side == Side.LEFT ? 0x7FE9FF : 0xFFC46B);
            float s = (float) (far * 0.011);
            Beams.ribbon(buffers, pose, camera, at.subtract(u.scale(s)), at.add(u.scale(s)), s, 0xFF000000 | c);
            Beams.ribbon(buffers, pose, camera, at.subtract(u.scale(s * 0.45)), at.add(u.scale(s * 0.45)), s * 0.45f, 0xFFFFFFFF);
            for (int i = -1; i <= 1; i += 2) {
                Beams.ribbon(buffers, pose, camera, at.add(r.scale(i * s * 2)), at.add(r.scale(i * s * 3.2)), s * 0.35f, 0xD0000000 | c);
                Beams.ribbon(buffers, pose, camera, at.add(u.scale(i * s * 2)), at.add(u.scale(i * s * 3.2)), s * 0.35f, 0xD0000000 | c);
            }
        }
    }

    static List<String> describe(Held r) {
        Remote.State s = r.now();
        List<String> l = new ArrayList<>();
        l.add(r.board() != null ? "feet" : r.hand() ? side(r).name().toLowerCase(Locale.ROOT) : "both");
        if (!r.name().equals("wii")) l.add("kind." + r.name()); // a Wii Remote is known by what it has
        if (!r.hand()) { if (s.gyro()) l.add("tilts"); return l; }
        if (r instanceof Remote) l.add(s.gyro() ? "gyro" : "no_gyro");
        if (r instanceof Remote && s.nunchuk()) l.add("nunchuk");
        if (s.sees()) l.add("bar");
        return l;
    }
}
