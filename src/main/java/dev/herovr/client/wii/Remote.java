package dev.herovr.client.wii;

import dev.herovr.HeroVR;

import java.io.IOException;

/**
 * Talks to one Wii Remote: buttons, how it is held (gyro, accelerometer and, with a sensor bar, the camera), how your hand
 * moves, and a Nunchuk if there is one. Runs in a thread of its own; everybody else reads {@link #now()}.
 * Bytes: wiibrew.org. The remote's own axes: X to its left, Y to its back end, Z out of its buttons.
 */
public final class Remote extends Held {
    public static final int LEFT = 1, RIGHT = 1 << 1, DOWN = 1 << 2, UP = 1 << 3, PLUS = 1 << 4, TWO = 1 << 8, ONE = 1 << 9, B = 1 << 10, A = 1 << 11, MINUS = 1 << 12, HOME = 1 << 15,
        /** The Nunchuk's. */ C = 1 << 16, Z = 1 << 17;
    private static final int BUTTONS = 0x9F1F;

    /**
     * yaw (to the right), pitch (up) and roll (clockwise) in degrees, from where it was centred. right/up/ahead: how fast your
     * hand goes, in metres a second. spin: degrees a second. Sticks from -1 to 1. gyro false: no Motion Plus, so it can't
     * tell left from right by itself.
     */
    public record State(float yaw, float pitch, float roll, double right, double up, double ahead, double spin, int buttons, boolean nunchuk, float stickX, float stickY, boolean gyro, boolean sees, int battery) {}

    public Remote(Link link) { super(link); }

    @Override public String name() { return board != null ? "board" : form == PRO ? "wiiu_pro" : classic ? "classic" : "wii"; }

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
            if (n >= 22 && in[0] == form) data(in);
            else if (n >= 7 && in[0] == 0x20) status(in);
        }
        return false;
    }

    private void rest(int ms) throws IOException { await(-1, ms); }

    // ---------------------------------------------------------------- setting it up

    /** Buttons, accelerometer, 10 bytes camera, 6 bytes extension, all the time. */
    private static final int MODE = 0x37,
        /** Buttons and 19 bytes extension: for what has no camera or accelerometer. */ PRO = 0x34;
    private boolean motionPlus, nunchuk, classic, plugged, expects;
    private volatile int form = MODE;
    private int battery = -1;
    private long last, checked, asked;

    @Override
    protected void run() throws IOException {
        last = System.nanoTime();
        send(0x15, 0);
        if (!await(0x20, 1500)) { send(0x15, 0); if (!await(0x20, 1500)) throw new IOException("it doesn't answer"); }
        status(in);
        lit = leds;
        send(0x11, lit << 4);
        extension();
        if (form == MODE) { accelerometer(); camera(); }
        mode();
        ready = true;
        HeroVR.LOG.info("{} {}: Motion Plus {}, Nunchuk {}, battery {}%", name(), id(), motionPlus, nunchuk, battery);
        while (open) loop();
    }

    /** Stop buzzing, lights off. */
    @Override protected void bye() throws IOException { rumbling = false; link.write(new byte[]{0x11, 0}); }

    private void loop() throws IOException {
        long t = System.nanoTime();
        boolean buzz = t < rumbleUntil;
        if (buzz != rumbling || lit != leds) { rumbling = buzz; lit = leds; send(0x11, lit << 4); }
        int n = link.read(in, 20);
        if (n > 0) {
            last = t;
            int what = in[0] & 255;
            if (what == form && n >= 22) data(in);
            else if (what == 0x20 && n >= 7) {
                boolean was = plugged;
                status(in);
                if (!motionPlus && was != plugged) { rest(150); extension(); }
                mode(); // it goes quiet after one of these
            } else if (what >= 0x30 && t - asked > 500_000_000L) mode(); // the system's own driver wanted something else
        } else if (t - last > 1_500_000_000L && t - asked > 1_500_000_000L) { asked = t; send(0x15, 0); }
        if (t - last > 6_000_000_000L) throw new IOException("nothing more came");
        if (again) { again = false; extension(); mode(); } // something was plugged in
        else if (!motionPlus && form == MODE && !classic && t - checked > 6_000_000_000L) { // or put on its end
            checked = t;
            byte[] id = get(REGISTERS, 0xA600FA, 6);
            if (id != null && (id[2] & 255) == 0xA6 && id[5] == 5) { extension(); mode(); }
        }
    }

    private boolean again;

    private void mode() throws IOException { asked = System.nanoTime(); send(0x12, 4, form); }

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
        nunchuk = classic = false;
        form = MODE;
        send(0x15, 0);
        if (await(0x20, 500)) status(in);
        if (plugged) {
            put(0xA400F0, 0x55); // no encryption
            put(0xA400FB, 0);
            rest(30);
            id = get(REGISTERS, 0xA400FA, 6);
            nunchuk = id != null && (id[2] & 255) == 0xA4 && id[3] == 0x20 && id[4] == 0 && id[5] == 0;
            if (nunchuk) stick(get(REGISTERS, 0xA40020, 16));
            if (id != null && (id[2] & 255) == 0xA4 && id[3] == 0x20) {
                if (id[4] == 1 && id[5] == 0x20) form = PRO;
                else if (id[4] == 4 && id[5] == 2) { form = PRO; scales(); }
                else if (id[5] == 1) { classic = true; put(0xA400FE, 1); } // a newer one could speak another way
            }
        }
        if (form != PRO) board = null;
        if (form == MODE && !classic) pad = null;
        if (form == PRO || classic) { if (kilos == null || classic) pad = Pad.NOTHING; else board = new Board(0, 0, false, false, 0); motionPlus = false; return; }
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
            pose.fresh();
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

    private boolean stickKnown;
    private long then;
    private float stickX, stickY;
    private int extra;

    private void data(byte[] b) {
        long t = System.nanoTime();
        double dt = then == 0 ? 0.01 : Math.clamp((t - then) / 1e9, 0.001, 0.05);
        then = t;
        if (form == PRO) { if (kilos != null) stand(b, dt); else pro(b); return; }
        double x = ((b[3] & 255) << 2 | b[1] >> 5 & 3), y = ((b[4] & 255) << 2 | b[2] >> 4 & 2), z = ((b[5] & 255) << 2 | b[2] >> 5 & 2);
        pose.pulled((x - zero[0]) / one[0], (y - zero[1]) / one[1], (z - zero[2]) / one[2]);
        if (motionPlus && (b[21] & 2) != 0) {
            turning(b);
            if (((b[20] & 1) != 0) != expects && t - checked > 1_500_000_000L) again = true; // plugged in or pulled out
        } else if (nunchuk) nunchuk(b);
        else if (motionPlus) pose.calm();
        pose.step(dt, motionPlus);
        look(b, dt);
        int own = ((b[1] & 255) | (b[2] & 255) << 8) & BUTTONS;
        if (classic) { classic(b, own); return; }
        say(pose.state(own | (nunchuk ? extra : 0), nunchuk, stickX, stickY, motionPlus, battery));
    }

    private void turning(byte[] b) {
        double[] deg = new double[3]; // yaw, roll, pitch
        boolean[] slow = {(b[19] & 2) != 0, (b[20] & 2) != 0, (b[19] & 1) != 0};
        for (int i = 0; i < 3; i++) {
            int raw = b[16 + i] & 255 | (b[19 + i] & 0xFC) << 6, s = slow[i] ? 1 : 0;
            deg[i] = (raw - rest[s][i]) * step[s][i];
        }
        pose.turning(deg[2], deg[1], deg[0]);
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

    private static float push(double d, double far) { float k = unit(d / far); return Math.abs(k) < 0.12f ? 0 : k; }

    /** The Classic Controller's and the Pro Controller's buttons are in the same places. Pressed is 0. */
    private static int keys(byte[] b, int at) {
        int e = ~b[at] & 255, f = ~b[at + 1] & 255;
        return bit(e, 128, Held.RIGHT) | bit(e, 64, Held.DOWN) | bit(e, 32, L1) | bit(e, 16, SELECT) | bit(e, 8, Held.HOME) | bit(e, 4, START) | bit(e, 2, R1)
            | bit(f, 128, L2) | bit(f, 64, SOUTH) | bit(f, 32, WEST) | bit(f, 16, EAST) | bit(f, 8, NORTH) | bit(f, 4, R2) | bit(f, 2, Held.LEFT) | bit(f, 1, Held.UP);
    }

    private void classic(byte[] b, int own) {
        int e = 16, x = b[e] & 255, y = b[e + 1] & 255, z = b[e + 2] & 255;
        if (x == 255 && y == 255 && z == 255) return;
        now = pose.state(0, false, 0, 0, false, battery);
        say(new Pad(push((x & 63) - 32, 24), push((y & 63) - 32, 24), push((x >> 3 & 0x18 | y >> 5 & 6 | z >> 7) - 16, 12), push((z & 31) - 16, 12), keys(b, e + 4) | bit(own, HOME, Held.HOME)));
    }

    /** The Wii U Pro Controller calls itself a Wii Remote with something plugged in. */
    private void pro(byte[] b) {
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) v[i] = push(((b[3 + i * 2] & 255 | (b[4 + i * 2] & 255) << 8) & 0xFFF) - 2048, 1100);
        int f = ~b[13] & 255;
        now = new State(0, 0, 0, 0, 0, 0, 0, 0, false, 0, 0, false, false, battery);
        say(new Pad(v[0], v[2], v[1], v[3], keys(b, 11) | bit(f, 2, L3) | bit(f, 1, R3)));
    }

    // ---------------------------------------------------------------- the Balance Board

    /** For each corner (front right, back right, front left, back left) what it says at 0, 17 and 34 kilos. */
    private int[][] kilos;
    private double weight, leanX, leanY, lightFor;

    private void scales() throws IOException {
        byte[] c = get(REGISTERS, 0xA40024, 24);
        int[][] k = new int[4][3];
        for (int i = 0; i < 12; i++) k[i % 4][i / 4] = c == null ? i / 4 * 1700 : word(c, i * 2);
        kilos = k;
    }

    /** Lean to walk, jump to jump. */
    private void stand(byte[] b, double dt) {
        double[] kg = new double[4];
        double all = 0;
        for (int i = 0; i < 4; i++) {
            int v = word(b, 3 + i * 2), a = kilos[i][0], m = kilos[i][1], z = kilos[i][2];
            kg[i] = v <= a ? 0 : v < m ? 17.0 * (v - a) / Math.max(1, m - a) : 17 + 17.0 * (v - m) / Math.max(1, z - m);
            all += kg[i];
        }
        boolean on = all > 12;
        if (on) {
            if (weight < 12) weight = all;
            if (all > weight * 0.8 && all < weight * 1.25) weight += (all - weight) * Math.min(1, dt);
            leanX += ((kg[0] + kg[1] - kg[2] - kg[3]) / all - leanX) * Math.min(1, dt * 12);
            leanY += ((kg[0] + kg[2] - kg[1] - kg[3]) / all - leanY) * Math.min(1, dt * 12);
            lightFor = 0;
        } else {
            lightFor += dt;
            if (lightFor > 1.2) { weight = 0; leanX = leanY = 0; } // you got off
        }
        // in the air for a moment, or your knees gave a real push
        boolean jump = weight > 12 && lightFor < 0.6 && (!on || all < weight * 0.35);
        now = new State(0, 0, 0, 0, 0, 0, 0, 0, false, 0, 0, false, false, battery);
        board = new Board(lean(leanX, 0.28), lean(leanY, 0.3), weight > 12, jump, all);
    }

    /** Nobody stands quite in the middle. */
    private static float lean(double v, double from) { return Math.abs(v) < from ? 0 : unit(Math.signum(v) * (Math.abs(v) - from) / 0.25 + Math.signum(v) * 0.35); }

    /** The sensor bar: two lights side by side. */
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
        pose.bar(bar ? (512 - (xs[0] + xs[1]) / 2.0) / 1024 * 42 : Double.NaN, dt, motionPlus);
    }

    @Override public String toString() { return id() + " " + now + " " + pad + " " + board; }
}
