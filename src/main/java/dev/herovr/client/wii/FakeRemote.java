package dev.herovr.client.wii;

import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * A made-up Wii Remote with Motion Plus and maybe a Nunchuk, for checking: it answers like a real one, byte by byte, and is
 * turned and moved by whoever holds it. From a file it takes lines like "right yaw 20 pitch 5 press 1024 push 2".
 */
public final class FakeRemote implements Link {
    private final Path file;
    private final String name;
    private final boolean plus;
    public boolean nunchuk, bar;
    /** Where it's going to, and how it gets there: degrees a second. */
    public double yaw, pitch, roll, speed = 200;
    /** Gs forwards, for a punch. */
    public double push;
    public int buttons, sticks = 0x8080;
    /** What a real gyro gets wrong. Degrees a second. */
    public double creep = 2.5;
    private double y, p, r;
    private Quaterniond held = new Quaterniond();
    private boolean on, active;
    private int turn;
    private boolean ext;
    public int rumbles, lights;
    private final Map<Integer, Integer> memory = new HashMap<>();
    private final ArrayDeque<byte[]> out = new ArrayDeque<>();
    private long last;

    public FakeRemote(String file, String name) { this(file, name, true, name.equals("left")); }

    /** What else can be plugged in. The Wii U Pro Controller and the Balance Board are remotes with nothing but that. */
    public static final int NONE = 0, WIIU = 1, CLASSIC = 2, BOARD = 3;
    private final int form;
    public double lx, ly, rx, ry;
    /** Kilos: front right, back right, front left, back left. */
    public volatile double[] kilos = new double[4];

    public FakeRemote(String file, String name, boolean plus, boolean nunchuk) { this(file, name, plus, nunchuk, NONE); }

    public FakeRemote(String file, String name, boolean plus, boolean nunchuk, int form) {
        this.form = form;
        this.file = file == null ? null : Path.of(file);
        this.name = name;
        this.plus = plus;
        this.nunchuk = nunchuk;
        int[] cal = {128, 129, 127, 0x1B, 154, 155, 153, 0x1B, 0x40, 0}; // the low bits: 01 10 11
        int sum = 0x55;
        for (int i = 0; i < 9; i++) sum += cal[i];
        cal[9] = sum & 255;
        put(0x16, cal);
        put(0xA600FA, 0, 0, 0xA6, 0x20, 0, 5);
        if (form == BOARD) for (int i = 0; i < 12; i++) { int v = 2000 + i % 4 * 100 + i / 4 * 1700; put(0xA40024 + i * 2, v >> 8, v & 255); }
        // zero in the middle, 0x4400 for 1200 and for 270 degrees a second, backwards for yaw and pitch like real ones
        put(0xA60020, 0x7F, 0, 0x80, 0x40, 0x81, 0, 0x3B, 0, 0xC4, 0x40, 0x3D, 0, 200, 0, 0, 0, 0x7F, 0, 0x80, 0x40, 0x81, 0, 0x3B, 0, 0xC4, 0x40, 0x3D, 0, 45, 0, 0, 0);
    }

    private void put(int at, int... b) { for (int i = 0; i < b.length; i++) memory.put(at + i, b[i]); }
    @Override public String id() { return "fake " + name; }
    @Override public void close() {}

    @Override
    public synchronized void write(byte[] b) {
        int what = b[0], at = (b.length > 4 ? (b[2] & 255) << 16 | (b[3] & 255) << 8 | b[4] & 255 : 0);
        if ((b[1] & 1) != 0) rumbles++;
        switch (what) {
            case 0x11 -> lights = b[1] >> 4 & 15;
            case 0x12 -> on = b[2] == (form == WIIU || form == BOARD ? 0x34 : 0x37);
            case 0x15 -> status();
            case 0x16 -> {
                for (int i = 0; i < b[5]; i++) memory.put(at + i, b[6 + i] & 255);
                byte[] ack = new byte[22];
                ack[0] = 0x22; ack[3] = 0x16;
                if (plus && at == 0xA600FE) { active = true; ext = b[6] == 5; put(0xA400FA, 0, 0, 0xA4, 0x20, b[6], 5); for (int i = 0; i < 6; i++) memory.remove(0xA600FA + i); out.add(ack); status(); return; }
                if (at == 0xA400F0 && active) { active = false; put(0xA600FA, 0, 0, 0xA6, 0x20, 0, 5); for (int i = 0; i < 6; i++) memory.remove(0xA400FA + i); out.add(ack); status(); return; }
                if (at == 0xA400FB && form != NONE) put(0xA400FA, 0, 0, 0xA4, 0x20, form == BOARD ? 4 : 1, form == WIIU ? 0x20 : form == CLASSIC ? 1 : 2);
                if (at == 0xA400FB && nunchuk) put(0xA400FA, 0, 0, 0xA4, 0x20, 0, 0);
                out.add(ack);
            }
            case 0x17 -> {
                byte[] a = new byte[22];
                int n = b[6];
                a[0] = 0x21; a[3] = (byte) (n - 1 << 4); a[4] = b[3]; a[5] = b[4];
                boolean there = !(at >= 0xA60000 && (!plus || active)) && !(at >= 0xA40000 && at < 0xA60000 && !nunchuk && !active && form == NONE);
                for (int i = 0; i < n; i++) { Integer v = memory.get(at + i); if (v != null) a[6 + i] = v.byteValue(); }
                if (!there || at == 0xA600FA && !memory.containsKey(at)) a[3] |= 7;
                out.add(a);
            }
            default -> {}
        }
    }

    private void status() { on = false; out.add(new byte[]{0x20, 0, 0, (byte) (nunchuk || active || form != NONE ? 2 : 0), 0, 0, (byte) 0x90}); }

    @Override
    public int read(byte[] into, int ms) {
        try { Thread.sleep(Math.min(ms, 9)); } catch (InterruptedException ignored) {}
        synchronized (this) {
            byte[] b = out.poll();
            if (b == null) { if (!on) return 0; b = report(); }
            System.arraycopy(b, 0, into, 0, b.length);
            return b.length;
        }
    }

    private void script() {
        if (file == null || !Files.isReadable(file)) return;
        try {
            for (String line : Files.readAllLines(file)) {
                String[] w = line.strip().split("\\s+");
                if (!w[0].equals(name)) continue;
                for (int i = 1; i + 1 < w.length; i += 2) {
                    double v = Double.parseDouble(w[i + 1]);
                    switch (w[i]) {
                        case "yaw" -> yaw = v; case "pitch" -> pitch = v; case "roll" -> roll = v; case "speed" -> speed = v; case "press" -> buttons = (int) v; case "push" -> push = v; case "stick" -> sticks = (int) v;
                        case "lx" -> lx = v; case "ly" -> ly = v; case "rx" -> rx = v; case "ry" -> ry = v;
                        default -> {}
                    }
                }
            }
        } catch (Exception ignored) {} // being written right now
    }

    private static double go(double from, double to, double most) { return from + Math.clamp(to - from, -most, most); }

    private static final int[] E = {0, Held.R1, Held.START, Held.HOME, Held.SELECT, Held.L1, Held.DOWN, Held.RIGHT}, F = {Held.UP, Held.LEFT, Held.R2, Held.NORTH, Held.EAST, Held.WEST, Held.SOUTH, Held.L2};

    private byte[] report() {
        script();
        int e = 0xFF, f = 0xFF;
        if (form != NONE) for (int i = 0; i < 8; i++) { if ((buttons & E[i]) != 0) e &= ~(1 << i); if ((buttons & F[i]) != 0) f &= ~(1 << i); }
        if (form == WIIU || form == BOARD) {
            byte[] w = new byte[22];
            w[0] = 0x34;
            double[] s = {lx, rx, ly, ry};
            for (int i = 0; i < 4; i++) {
                int v = form == WIIU ? (int) (2048 + s[i] * 1100) : (int) (2000 + i * 100 + kilos[i] * 100);
                w[3 + i * 2] = (byte) (form == WIIU ? v : v >> 8);
                w[4 + i * 2] = (byte) (form == WIIU ? v >> 8 : v);
            }
            if (form == WIIU) { w[11] = (byte) e; w[12] = (byte) f; w[13] = (byte) (0xFF & ~((buttons & Held.L3) != 0 ? 2 : 0) & ~((buttons & Held.R3) != 0 ? 1 : 0)); }
            return w;
        }
        long t = System.nanoTime();
        double dt = last == 0 ? 0.01 : Math.clamp((t - last) / 1e9, 0.001, 0.05);
        last = t;
        y = go(y, yaw, speed * dt); p = go(p, pitch, speed * dt); r = go(r, roll, speed * dt);
        // room: X left, Y back, Z up. Yaw to the right is against Z, up is against X, clockwise is against Y.
        Quaterniond next = new Quaterniond().rotateZ(Math.toRadians(-y)).rotateX(Math.toRadians(-p)).rotateY(Math.toRadians(-r));
        Quaterniond step = held.conjugate(new Quaterniond()).mul(next);
        if (step.w < 0) step.set(-step.x, -step.y, -step.z, -step.w);
        double angle = 2 * Math.acos(Math.min(1, step.w)), s = Math.sqrt(Math.max(1e-18, 1 - step.w * step.w));
        Vector3d w = angle < 1e-7 ? new Vector3d() : new Vector3d(step.x, step.y, step.z).div(s).mul(Math.toDegrees(angle) / dt);
        held = next;
        Vector3d pull = held.conjugate(new Quaterniond()).transform(new Vector3d(0, 0, 1)).add(0, -push, 0);
        byte[] b = new byte[22];
        double[] zero = {128 * 4 + 1, 129 * 4 + 2, 127 * 4 + 3}, v = {pull.x, pull.y, pull.z};
        int[] a = new int[3];
        for (int i = 0; i < 3; i++) a[i] = (int) Math.clamp(Math.round(zero[i] + v[i] * 104), 0, 1023);
        b[0] = 0x37;
        b[1] = (byte) (buttons & 0x1F | (a[0] & 3) << 5);
        b[2] = (byte) (buttons >> 8 & 0x9F | (a[1] >> 1 & 1) << 5 | (a[2] >> 1 & 1) << 6);
        for (int i = 0; i < 3; i++) b[3 + i] = (byte) (a[i] >> 2);
        Arrays.fill(b, 6, 16, (byte) 0xFF);
        if (bar && Math.abs(y) < 18 && Math.abs(p) < 13) {
            int cx = (int) (512 - y / 42 * 1024), cy = 384, x1 = Math.clamp(cx - 90, 0, 1022), x2 = Math.clamp(cx + 90, 0, 1022);
            b[6] = (byte) x1; b[7] = (byte) cy; b[8] = (byte) ((cy >> 8) << 6 | (x1 >> 8) << 4 | (cy >> 8) << 2 | x2 >> 8); b[9] = (byte) x2; b[10] = (byte) cy;
        }
        if (form == CLASSIC) {
            int x = (int) (32 + lx * 24), y2 = (int) (32 + ly * 24), rx5 = (int) (16 + rx * 12), ry5 = (int) (16 + ry * 12);
            b[1] &= 0x60; b[2] &= 0x60;
            b[16] = (byte) (x | (rx5 >> 3) << 6); b[17] = (byte) (y2 | (rx5 >> 1 & 3) << 6); b[18] = (byte) (ry5 | (rx5 & 1) << 7);
            b[20] = (byte) e; b[21] = (byte) f;
            return b;
        }
        int keys = (buttons & Remote.C) != 0 ? 0 : 1, z = (buttons & Remote.Z) != 0 ? 0 : 1;
        if (active && !(ext && nunchuk && turn++ % 2 == 0)) {
            double[] rate = {w.z + creep, w.y - creep, w.x + creep * 0.5}, mid = {0x7F00 / 4.0, 0x8040 / 4.0, 0x8100 / 4.0};
            int[] raw = new int[3];
            boolean[] slow = new boolean[3];
            for (int i = 0; i < 3; i++) { slow[i] = Math.abs(rate[i]) < 300; raw[i] = (int) Math.clamp(Math.round(mid[i] + rate[i] * 4352 / (slow[i] ? 270 : 1200)), 0, 16383); }
            for (int i = 0; i < 3; i++) { b[16 + i] = (byte) raw[i]; b[19 + i] = (byte) (raw[i] >> 6 & 0xFC); }
            b[19] |= (byte) ((slow[0] ? 2 : 0) | (slow[2] ? 1 : 0));
            b[20] |= (byte) ((slow[1] ? 2 : 0) | (nunchuk ? 1 : 0));
            b[21] |= 2;
        } else if (nunchuk) {
            b[16] = (byte) (sticks >> 8); b[17] = (byte) sticks;
            b[18] = b[19] = b[20] = (byte) 0x80;
            b[21] = (byte) (active ? keys << 3 | z << 2 : keys << 1 | z);
        }
        return b;
    }
}
