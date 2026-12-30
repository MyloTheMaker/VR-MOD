package dev.herovr.client.wii;

import dev.herovr.HeroVR;
import dev.herovr.gear.Side;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * One controller, whatever it is, read in a thread of its own. Either it's in one hand and points and moves with it (a Wii
 * Remote, a Joy-Con): then {@link #now()} says how. Or it takes both hands: then {@link #pad()} has its sticks and buttons.
 * Or you stand on it: {@link #board()}. A new kind extends this or {@link Reader} and gets a line in {@link Kinds}.
 */
public abstract class Held {
    /** A two-handed one's buttons, by where they are. */
    public static final int SOUTH = 1, EAST = 1 << 1, WEST = 1 << 2, NORTH = 1 << 3, L1 = 1 << 4, R1 = 1 << 5, L2 = 1 << 6, R2 = 1 << 7, SELECT = 1 << 8, START = 1 << 9, L3 = 1 << 10, R3 = 1 << 11,
        UP = 1 << 12, DOWN = 1 << 13, LEFT = 1 << 14, RIGHT = 1 << 15, HOME = 1 << 16;

    /** Sticks from -1 to 1, up and right are plus. */
    public record Pad(float lx, float ly, float rx, float ry, int buttons) {
        static final Pad NOTHING = new Pad(0, 0, 0, 0, 0);
    }

    /** Leaning from -1 to 1, right and forwards are plus. on: somebody stands there. */
    public record Board(float x, float y, boolean on, boolean jump, double kg) {}

    protected static final Remote.State NOTHING = new Remote.State(0, 0, 0, 0, 0, 0, 0, 0, false, 0, 0, false, false, -1);
    protected volatile Remote.State now = NOTHING;
    protected volatile Pad pad;
    protected volatile Board board;
    protected volatile boolean open = true, ready;
    protected volatile long rumbleUntil;
    protected volatile int leds = 1, glow = 0x2B8FB0;
    /** The other half is there as well. */
    volatile boolean paired;
    private final AtomicInteger hit = new AtomicInteger();
    protected final Link link;
    protected final Pose pose = new Pose();
    final Thread thread;

    protected Held(Link link) {
        this.link = link;
        thread = new Thread(() -> {
            try { run(); } catch (Throwable t) { if (open) HeroVR.LOG.info("{} ({}) is gone: {}", name(), id(), t.toString()); } finally {
                open = false;
                now = NOTHING;
                pad = null;
                board = null;
                try { bye(); } catch (Throwable ignored) {}
                link.close();
            }
        }, "HeroVR controller");
        thread.setDaemon(true);
    }

    /** Until it's gone or not {@link #open}. */
    protected abstract void run() throws Exception;
    /** Lights off and the like. */
    protected void bye() throws Exception {}
    /** What it's called, the end of a language key. */
    public abstract String name();

    @SuppressWarnings("unchecked") public <T extends Held> T start() { thread.start(); return (T) this; }
    public final Remote.State now() { return now; }
    public final Pad pad() { return pad; }
    public final Board board() { return board; }
    /** Is it in one hand? */
    public final boolean hand() { return pad == null && board == null; }
    /** The only hand it's made for, or null. */
    public Side made() { return null; }
    /** Is "yes" on the right one, like Nintendo has it? */
    public boolean nintendo() { return true; }
    /** Everything pressed since the last time you asked, however short. */
    public final int pressed() { return hit.getAndSet(0); }
    public final boolean open() { return open; }
    public final boolean ready() { return ready && open; }
    public final String id() { return link.id(); }
    public final void close() { open = false; }
    /** Where it points now is straight ahead. */
    public final void centre() { pose.recentre = true; }
    public final void rumble(float seconds) { rumbleUntil = Math.max(rumbleUntil, System.nanoTime() + (long) (Math.min(1, seconds) * 1e9)); }
    /** One bit for each light, and a color for those that have one. */
    public final void lights(int bits, int color) { leds = bits; glow = color; }
    /** How far it was turned since you last asked, for aiming with a two-handed one: degrees to the right and up. */
    public final double[] turned() { return pose.turned(); }

    protected final void say(Remote.State s) { int b = s.buttons(), was = now.buttons(); hit.getAndUpdate(h -> h | b & ~was); now = s; }
    protected final void say(Pad p) { int b = p.buttons, was = pad == null ? 0 : pad.buttons; hit.getAndUpdate(h -> h | b & ~was); pad = p; }

    static int u(byte[] b, int i) { return b[i] & 255; }
    static int s16(byte[] b, int i) { return (short) (b[i] & 255 | b[i + 1] << 8); }
    static int bit(int v, int mask, int button) { return (v & mask) != 0 ? button : 0; }
    static float unit(double v) { return (float) Math.clamp(v, -1, 1); }
}
