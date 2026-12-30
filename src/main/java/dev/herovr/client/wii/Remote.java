package dev.herovr.client.wii;

import dev.herovr.HeroVR;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Talks to one Wii Remote: buttons, how it is held (gyro, accelerometer and, with a sensor bar, the camera), how your hand
 * moves, and a Nunchuk if there is one. Runs in a thread of its own; everybody else reads {@link #now()}.
 * Bytes: wiibrew.org. The remote's own axes: X to its left, Y to its back end, Z out of its buttons.
 */
public final class Remote {
    public static final int LEFT = 1, RIGHT = 1 << 1, DOWN = 1 << 2, UP = 1 << 3, PLUS = 1 << 4, TWO = 1 << 8, ONE = 1 << 9, B = 1 << 10, A = 1 << 11, MINUS = 1 << 12, HOME = 1 << 15,
        /** The Nunchuk's. */ C = 1 << 16, Z = 1 << 17;
    private static final int BUTTONS = 0x9F1F;

    /**
     * yaw (to the right), pitch (up) and roll (clockwise) in degrees, from where it was centred. right/up/ahead: how fast your
     * hand goes, in metres a second. spin: degrees a second. Sticks from -1 to 1. gyro false: no Motion Plus, so it can't
     * tell left from right by itself.
     */
    public record State(float yaw, float pitch, float roll, double right, double up, double ahead, double spin, int buttons, boolean nunchuk, float stickX, float stickY, boolean gyro, boolean sees, int battery) {}

    private static final State NOTHING = new State(0, 0, 0, 0, 0, 0, 0, 0, false, 0, 0, false, false, -1);
    private volatile State now = NOTHING;
    private volatile boolean open = true, ready, recentre;
    private volatile long rumbleUntil;
    private volatile int leds = 1;
    private final AtomicInteger hit = new AtomicInteger();
    private final Link link;
    final Thread thread;

    public Remote(Link link) {
        this.link = link;
        thread = new Thread(this::run, "HeroVR Wii Remote");
        thread.setDaemon(true);
    }

    public Remote start() { thread.start(); return this; }
    public State now() { return now; }
    /** Everything pressed since the last time you asked, however short. */
    public int pressed() { return hit.getAndSet(0); }
    public boolean open() { return open; }
    public boolean ready() { return ready && open; }
    public String id() { return link.id(); }
    public void close() { open = false; }
    /** Where it points now is straight ahead. */
    public void centre() { recentre = true; }
    public void rumble(float seconds) { rumbleUntil = Math.max(rumbleUntil, System.nanoTime() + (long) (Math.min(1, seconds) * 1e9)); }
    /** One bit for each light. */
    public void lights(int bits) { leds = bits; }

    // ---------------------------------------------------------------- bytes

    private boolean rumbling;
    private int lit = -1;
    private final byte[] in = new byte[64];

    private void send(int... bytes) throws IOException {
        byte[] b = new byte[bytes.length];
        for (int i = 0; i < b.length; i++) b[i] = (byte) bytes[i];
        if (rumbling) b[1] |= 1; // every report says it again
        link.write(b);
    }

    private static final int EEPROM = 0, REGISTERS = 4;

    private void put(int at, int... data) throws IOException {
        int[] r = new int[22];
        r[0] = 0x16; r[1] = REGISTERS; r[2] = at >> 16; r[3] = at >> 8; r[4] = at; r[5] = data.length;
        System.arraycopy(data, 0, r, 6, data.length);
        send(r);
        await(0x22, 250);
    }

    /** Null when there's nothing there. */
    private byte[] get(int space, int at, int size) throws IOException {
        byte[] all = new byte[size];
        for (int from = 0; from < size; from += 16) {
            int n = Math.min(16, size - from), a = at + from;
            send(0x17, space, a >> 16, a >> 8, a, n >> 8, n);
            long until = System.nanoTime() + 500_000_000L;
            while (true) {
                if (!await(0x21, 250)) { if (System.nanoTime() > until) return null; continue; }
                if ((in[4] & 255) != (a >> 8 & 255) || (in[5] & 255) != (a & 255)) continue; // somebody else's question
                if ((in[3] & 15) != 0) return null;
                System.arraycopy(in, 6, all, from, n);
                break;
            }
        }
        return all;
    }

    /** Reads until this kind of report comes. What else comes meanwhile counts as well. */
    private boolean await(int what, int ms) throws IOException {
        long until = System.nanoTime() + ms * 1_000_000L;
        while (open) {
            int left = (int) ((until - System.nanoTime()) / 1_000_000L);
            if (left <= 0) return false;
            int n = link.read(in, Math.min(left, 50));
            if (n <= 0) continue;
            last = System.nanoTime();
            if ((in[0] & 255) == what) return true;
            if (n >= 22 && in[0] == MODE) data(in);
            else if (n >= 7 && in[0] == 0x20) status(in);
        }
        return false;
    }

    private void rest(int ms) throws IOException { await(-1, ms); }

    // ---------------------------------------------------------------- setting it up

    /** Buttons, accelerometer, 10 bytes camera, 6 bytes extension, all the time. */
    private static final byte MODE = 0x37;
    private boolean motionPlus, nunchuk, plugged, expects;
    private int battery = -1;
    private long last, checked, asked;

    private void run() {
        try {
            last = System.nanoTime();
            send(0x15, 0);
            if (!await(0x20, 1500)) { send(0x15, 0); if (!await(0x20, 1500)) throw new IOException("it doesn't answer"); }
            status(in);
            lit = leds;
            send(0x11, lit << 4);
            accelerometer();
            extension();
            camera();
            mode();
            ready = true;
            HeroVR.LOG.info("Wii Remote {}: Motion Plus {}, Nunchuk {}, battery {}%", id(), motionPlus, nunchuk, battery);
            while (open) loop();
        } catch (Throwable t) {
            if (open) HeroVR.LOG.info("Wii Remote {} is gone: {}", id(), t.toString());
        } finally {
            open = false;
            now = NOTHING;
            try { rumbling = false; link.write(new byte[]{0x11, 0}); } catch (Throwable ignored) {} // stop buzzing, lights off
            link.close();
        }
    }

    private void loop() throws IOException {
        long t = System.nanoTime();
        boolean buzz = t < rumbleUntil;
        if (buzz != rumbling || lit != leds) { rumbling = buzz; lit = leds; send(0x11, lit << 4); }
        int n = link.read(in, 20);
        if (n > 0) {
            last = t;
            int what = in[0] & 255;
            if (what == MODE && n >= 22) data(in);
            else if (what == 0x20 && n >= 7) {
                boolean was = plugged;
                status(in);
                if (!motionPlus && was != plugged) { rest(150); extension(); }
                mode(); // it goes quiet after one of these
            } else if (what >= 0x30 && t - asked > 500_000_000L) mode(); // the system's own driver wanted something else
        } else if (t - last > 1_500_000_000L && t - asked > 1_500_000_000L) { asked = t; send(0x15, 0); }
        if (t - last > 6_000_000_000L) throw new IOException("nothing more came");
        if (again || !motionPlus && t - checked > 6_000_000_000L) { again = false; extension(); mode(); } // something was plugged in
    }

    private boolean again;

    private void mode() throws IOException { asked = System.nanoTime(); send(0x12, 4, MODE); }

    private void status(byte[] b) {
        plugged = (b[3] & 2) != 0;
        battery = Math.min(100, (b[6] & 255) * 100 / 0xC0);
    }

    private final double[] zero = {512, 512, 512}, one = {104, 104, 104};

    private void accelerometer() throws IOException {
        for (int at : new int[]{0x16, 0x20}) { // there are two copies
            byte[] c = get(EEPROM, at, 10);
            if (c == null) continue;
            int sum = 0x55;
            for (int i = 0; i < 9; i++) sum += c[i] & 255;
            if ((sum & 255) != (c[9] & 255)) continue;
            double[] z = new double[3], o = new double[3];
            boolean fine = true;
            for (int i = 0; i < 3; i++) {
                z[i] = (c[i] & 255) << 2 | c[3] >> 4 - 2 * i & 3;
                o[i] = ((c[4 + i] & 255) << 2 | c[7] >> 4 - 2 * i & 3) - z[i];
                fine &= o[i] > 50 && o[i] < 200;
            }
            if (!fine) continue;
            System.arraycopy(z, 0, zero, 0, 3);
            System.arraycopy(o, 0, one, 0, 3);
            return;
        }
    }

    /** Fast and slow: raw zero for yaw, roll and pitch, and degrees a second for one step. Without its own data, what they are on most. */
    private final double[][] rest = {{8192, 8192, 8192}, {8192, 8192, 8192}}, step = {{1200 / 4352.0, 1200 / 4352.0, 1200 / 4352.0}, {270 / 4352.0, 270 / 4352.0, 270 / 4352.0}};

    /** Looks what's plugged in (a Nunchuk) or built in (Motion Plus) and gets both to talk. */
    private void extension() throws IOException {
        checked = System.nanoTime();
        byte[] id = get(REGISTERS, 0xA400FA, 6);
        if (id != null && (id[2] & 255) == 0xA4 && id[5] == 5) { put(0xA400F0, 0x55); rest(200); } // still on from before: off, or the Nunchuk hides
        nunchuk = false;
        send(0x15, 0);
        if (await(0x20, 500)) status(in);
        if (plugged) {
            put(0xA400F0, 0x55); // no encryption
            put(0xA400FB, 0);
            rest(30);
            id = get(REGISTERS, 0xA400FA, 6);
            nunchuk = id != null && (id[2] & 255) == 0xA4 && id[3] == 0x20 && id[4] == 0 && id[5] == 0;
            if (nunchuk) stick(get(REGISTERS, 0xA40020, 16));
        }
        id = get(REGISTERS, 0xA600FA, 6);
        motionPlus = id != null && (id[2] & 255) == 0xA6 && id[5] == 5;
        if (motionPlus) {
            put(0xA600F0, 0x55);
            byte[] c = get(REGISTERS, 0xA60020, 32);
            if (c != null) for (int speed = 0; speed < 2; speed++) for (int i = 0; i < 3; i++) {
                int from = speed * 16, z = word(c, from + i * 2), s = word(c, from + 6 + i * 2), degrees = (c[from + 12] & 255) * 6;
                double each = Math.abs(s - z) / 4.0; // 16 bits there, 14 in a report
                if (degrees < 60 || degrees > 3000 || each < 1500 || each > 8000 || z < 24000 || z > 41000) continue; // that can't be right
                rest[speed][i] = z / 4.0;
                step[speed][i] = degrees / each;
            }
            expects = plugged; // from here on Motion Plus itself counts as plugged in
            put(0xA600FE, nunchuk ? 5 : 4);
            rest(120);
            settled = false;
        }
    }

    private static int word(byte[] b, int at) { return (b[at] & 255) << 8 | b[at + 1] & 255; }

    private int midX = 128, midY = 128, farX = 96, farY = 96;

    private void stick(byte[] c) {
        midX = midY = 128;
        farX = farY = 96;
        if (c == null) return;
        int sum = 0x55;
        for (int i = 0; i < 14; i++) sum += c[i] & 255;
        int mx = c[10] & 255, my = c[13] & 255, wx = ((c[8] & 255) - (c[9] & 255)) / 2, wy = ((c[11] & 255) - (c[12] & 255)) / 2;
        if ((sum & 255) != (c[14] & 255) || Math.abs(mx - 128) > 40 || Math.abs(my - 128) > 40 || wx < 50 || wy < 50) return; // copies often have nonsense there
        midX = mx; midY = my; farX = wx; farY = wy;
    }

    private void camera() throws IOException {
        send(0x13, 4); rest(50);
        send(0x1A, 4); rest(50);
        put(0xB00030, 8); rest(50);
        put(0xB00000, 0x02, 0, 0, 0x71, 1, 0, 0xAA, 0, 0x64); rest(50);
        put(0xB0001A, 0x63, 3); rest(50);
        put(0xB00033, 1); rest(50);
        put(0xB00030, 8); rest(50);
    }

    // ---------------------------------------------------------------- what it means

    /** From the remote's axes to a room with the same ones: X left, Y towards you, Z up. */
    private final Quaterniond held = new Quaterniond();
    private final Vector3d turn = new Vector3d(), pull = new Vector3d(0, 0, 1), thrust = new Vector3d();
    private final double[] bias = new double[3];
    private boolean settled, centred, stickKnown;
    private double centre;
    private long then;
    private float stickX, stickY;
    private int extra;

    private void data(byte[] b) {
        long t = System.nanoTime();
        double dt = then == 0 ? 0.01 : Math.clamp((t - then) / 1e9, 0.001, 0.05);
        then = t;
        double x = ((b[3] & 255) << 2 | b[1] >> 5 & 3), y = ((b[4] & 255) << 2 | b[2] >> 4 & 2), z = ((b[5] & 255) << 2 | b[2] >> 5 & 2);
        pull.set((x - zero[0]) / one[0], (y - zero[1]) / one[1], (z - zero[2]) / one[2]);
        if (motionPlus && (b[21] & 2) != 0) {
            turning(b);
            if (((b[20] & 1) != 0) != expects && t - checked > 1_500_000_000L) again = true; // plugged in or pulled out
        } else if (nunchuk) nunchuk(b);
        else if (motionPlus && !nunchuk) turn.mul(0.9);
        step(dt, b);
        int buttons = ((b[1] & 255) | (b[2] & 255) << 8) & BUTTONS | (nunchuk ? extra : 0);
        hit.getAndUpdate(h -> h | buttons & ~now.buttons);
        Vector3d f = held.transform(new Vector3d(0, -1, 0)), side = held.transform(new Vector3d(1, 0, 0)), w = held.transform(new Vector3d(turn));
        // your forearm is about that long: a turn of the wrist or arm moves your hand sideways
        Vector3d swing = w.cross(new Vector3d(f).mul(0.4), new Vector3d());
        Vector3d v = swing.length() > 0.9 ? swing : thrust;
        double yaw = Math.toDegrees(Math.atan2(-f.x, -f.y));
        if (recentre) { recentre = false; centred = true; centre = yaw; }
        double flat = Math.hypot(f.x, f.y);
        now = new State(motionPlus || seen ? wrap(yaw - centre) : 0, (float) Math.toDegrees(Math.asin(Math.clamp(f.z, -1, 1))), flat < 0.2 ? 0 : (float) Math.toDegrees(Math.asin(Math.clamp(side.z, -1, 1))),
            -v.x, v.z, -v.y, Math.toDegrees(turn.length()), buttons, nunchuk, nunchuk ? stickX : 0, nunchuk ? stickY : 0, motionPlus, seen, battery);
    }

    private static float wrap(double d) { d %= 360; return (float) (d > 180 ? d - 360 : d < -180 ? d + 360 : d); }

    private void turning(byte[] b) {
        double[] deg = new double[3]; // yaw, roll, pitch
        boolean[] slow = {(b[19] & 2) != 0, (b[20] & 2) != 0, (b[19] & 1) != 0};
        for (int i = 0; i < 3; i++) {
            int raw = b[16 + i] & 255 | (b[19 + i] & 0xFC) << 6, s = slow[i] ? 1 : 0;
            deg[i] = (raw - rest[s][i]) * step[s][i];
        }
        still(deg);
        turn.set(Math.toRadians(deg[2] - bias[2]), Math.toRadians(deg[1] - bias[1]), Math.toRadians(deg[0] - bias[0]));
        if (turn.length() < 0.004) turn.zero();
    }

    private final double[] sum = new double[3], low = new double[3], high = new double[3];
    private int quiet;

    /** Every gyro says something even when nothing turns. Whenever it lies still for half a second, that is learnt again. */
    private void still(double[] deg) {
        if (quiet == 0) for (int i = 0; i < 3; i++) { sum[i] = 0; low[i] = high[i] = deg[i]; }
        for (int i = 0; i < 3; i++) { sum[i] += deg[i]; low[i] = Math.min(low[i], deg[i]); high[i] = Math.max(high[i], deg[i]); }
        quiet++;
        for (int i = 0; i < 3; i++) if (high[i] - low[i] > (settled ? 1.6 : 4) || Math.abs(deg[i] - (settled ? bias[i] : 0)) > (settled ? 3 : 25)) { quiet = 0; return; }
        if (quiet < 50) return;
        for (int i = 0; i < 3; i++) bias[i] = settled ? bias[i] + 0.4 * (sum[i] / quiet - bias[i]) : sum[i] / quiet;
        settled = true;
        quiet = 0;
        if (!centred && !seen) recentre = true; // the first time it's quiet it probably points at the screen
    }

    private void nunchuk(byte[] b) {
        int e = 16, sx = b[e] & 255, sy = b[e + 1] & 255;
        if (sx == 255 && sy == 255) return; // not awake yet
        if (!stickKnown) { stickKnown = true; if (Math.abs(sx - midX) < 30 && Math.abs(sy - midY) < 30) { midX = sx; midY = sy; } }
        stickX = push(sx - midX, farX);
        stickY = push(sy - midY, farY);
        boolean c = motionPlus ? (b[e + 5] & 8) == 0 : (b[e + 5] & 2) == 0, z = motionPlus ? (b[e + 5] & 4) == 0 : (b[e + 5] & 1) == 0;
        extra = (c ? C : 0) | (z ? Z : 0);
    }

    private static float push(int d, int far) { float k = Math.clamp(d / (float) far, -1, 1); return Math.abs(k) < 0.12f ? 0 : k; }

    private boolean seen;
    private double seenFor;

    private void step(double dt, byte[] b) {
        double w = turn.length();
        if (motionPlus && w > 0) held.mul(about(new Vector3d(turn).div(w), w * dt)).normalize();
        // up is where gravity says it is, unless you're swinging it
        double g = pull.length(), sure = Math.max(0, 1 - Math.abs(g - 1) * 5);
        if (g > 0.2 && sure > 0) towards(held.transform(new Vector3d(pull)).normalize(), new Vector3d(0, 0, 1), Math.min(1, dt * sure * (motionPlus ? settled ? 1.2 : 6 : 9)));
        look(b, dt);
        if (!motionPlus && !seen) { // nothing knows about left and right: straight ahead
            Vector3d f = held.transform(new Vector3d(0, -1, 0));
            if (Math.hypot(f.x, f.y) > 0.3) held.premul(new Quaterniond().rotationZ(Math.atan2(f.x, -f.y) * -Math.min(1, dt * 6)));
        }
        // a punch: what's left without gravity, added up, and forgotten again soon
        Vector3d push = held.transform(new Vector3d(pull)).sub(0, 0, 1);
        if (push.length() < 0.25 || motionPlus && w > 4.5) push.zero();
        thrust.fma(9.81 * dt, push).mul(Math.exp(-dt / (motionPlus && w > 4.5 ? 0.05 : 0.2)));
    }

    private static Quaterniond about(Vector3d axis, double angle) { return new Quaterniond().rotationAxis(angle, axis.x, axis.y, axis.z); }

    /** Turns the whole room a bit so that a gets closer to b. */
    private void towards(Vector3d a, Vector3d b, double k) {
        Vector3d axis = a.cross(b, new Vector3d());
        double s = axis.length();
        if (s < 1e-5) { if (a.dot(b) > 0) return; axis.set(1, 0, 0); } else axis.div(s);
        held.premul(about(axis, Math.atan2(s, a.dot(b)) * k)).normalize();
    }

    /** The sensor bar: two lights side by side. It lies straight ahead, so yaw can't creep away. */
    private void look(byte[] b, double dt) {
        int[] xs = new int[4], ys = new int[4];
        int n = 0;
        for (int pair = 0; pair < 2; pair++) {
            int o = 6 + pair * 5, h = b[o + 2] & 255;
            int x1 = b[o] & 255 | (h & 0x30) << 4, y1 = b[o + 1] & 255 | (h & 0xC0) << 2, x2 = b[o + 3] & 255 | (h & 3) << 8, y2 = b[o + 4] & 255 | (h & 0x0C) << 6;
            if (y1 < 768) { xs[n] = x1; ys[n++] = y1; }
            if (y2 < 768) { xs[n] = x2; ys[n++] = y2; }
        }
        double wide = n < 2 ? 0 : Math.abs(xs[0] - xs[1]);
        boolean bar = n >= 2 && n <= 3 && wide > 50 && wide < 600 && Math.abs(ys[0] - ys[1]) < wide * 0.45;
        seenFor = bar ? seenFor + dt : 0;
        if (!bar) { if (!motionPlus) seen = false; return; }
        if (seenFor < 0.2) return;
        seen = true;
        Vector3d f = held.transform(new Vector3d(0, -1, 0));
        double want = Math.toRadians((512 - (xs[0] + xs[1]) / 2.0) / 1024 * 42), is = Math.atan2(-f.x, -f.y), off = Math.IEEEremainder(is - want, Math.PI * 2);
        held.premul(new Quaterniond().rotationZ(off * Math.min(1, dt * (motionPlus ? 0.8 : 12)))).normalize();
    }

    @Override public String toString() { return id() + " " + now + " " + Arrays.toString(bias); }
}
