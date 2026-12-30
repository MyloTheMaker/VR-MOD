package dev.herovr.client.wii;

import dev.herovr.gear.Side;

import java.io.IOException;

/**
 * Joy-Cons, one for each hand like Wii Remotes; the Switch Pro Controller and the SNES and N64 ones for Switch Online, for
 * both. They only say half of what they know until they're told to. What means what: dekuNukem's notes, SDL for the axes.
 */
final class SwitchPad extends Reader {
    private final int product;
    private int count, step;
    private long said;
    private boolean full;
    private final double[][] mid = {{2048, 2048}, {2048, 2048}}, more = {{1350, 1350}, {1350, 1350}}, less = {{1350, 1350}, {1350, 1350}};
    private static final int[] QUIET = {0, 1, 0x40, 0x40, 0, 1, 0x40, 0x40}, BUZZ = {0x04, 0x48, 0x60, 0x60, 0x04, 0x48, 0x60, 0x60};

    SwitchPad(Link link, int product) { super(link); this.product = product; }

    private boolean left() { return product == 0x2006; }
    private boolean right() { return product == 0x2007; }
    @Override public Side made() { return left() ? Side.LEFT : right() ? Side.RIGHT : null; }
    @Override public String name() { return left() ? "joycon_left" : right() ? "joycon_right" : product == 0x2017 ? "snes" : product == 0x2019 ? "n64" : "switch_pro"; }

    private void ask(int what, int... args) throws IOException {
        byte[] b = new byte[49];
        b[0] = 1;
        b[1] = (byte) (count++ & 15);
        for (int i = 0; i < 8; i++) b[2 + i] = (byte) QUIET[i];
        b[10] = (byte) what;
        for (int i = 0; i < args.length; i++) b[11 + i] = (byte) args[i];
        link.write(b);
    }

    @Override
    protected void hello() throws IOException {
        if (!link.usb()) return;
        byte[] in = new byte[1024];
        for (int c : new int[]{2, 3, 2, 4}) { byte[] b = new byte[64]; b[0] = (byte) 0x80; b[1] = (byte) c; link.write(b); link.read(in, 60); }
    }

    @Override
    protected void later(long t) throws IOException {
        // one thing at a time, and again until it listens
        if (t - said < (step < 5 ? 70_000_000L : 1_500_000_000L) || step >= 5 && full) return;
        said = t;
        switch (step++) {
            case 0 -> ask(0x10, 0x3D, 0x60, 0, 0, 18); // its sticks, measured in the factory
            case 1 -> ask(0x40, 1); // motion
            case 2 -> ask(0x48, 1); // rumble
            case 3 -> ask(0x30, leds);
            default -> { ask(3, 0x30); step = 5; } // everything, 60 times a second
        }
    }

    private int lit = -1;

    @Override
    protected void show(boolean buzz) throws IOException {
        if (lit != leds) { lit = leds; ask(0x30, leds); }
        byte[] b = new byte[49];
        b[0] = 0x10;
        b[1] = (byte) (count++ & 15);
        for (int i = 0; i < 8; i++) b[2 + i] = (byte) (buzz ? BUZZ : QUIET)[i];
        link.write(b);
    }

    private static int lo(byte[] r, int i) { return u(r, i) | (u(r, i + 1) & 15) << 8; }
    private static int hi(byte[] r, int i) { return u(r, i + 1) >> 4 | u(r, i + 2) << 4; }
    private float axis(int stick, int k, int v) { double d = v - mid[stick][k]; float a = unit(d / (d > 0 ? more : less)[stick][k]); return Math.abs(a) < 0.12f ? 0 : a; }

    @Override
    protected void take(byte[] r, int n, double dt) {
        int kind = u(r, 0);
        if (kind == 0x21 && n >= 38 && u(r, 14) == 0x10 && u(r, 15) == 0x3D && u(r, 16) == 0x60) numbers(r);
        if (kind != 0x30 && kind != 0x21 || n < 13) return;
        if (kind == 0x30) full = true;
        if (!full) return;
        int a = u(r, 3), b = u(r, 4), c = u(r, 5), battery = Math.min(100, (u(r, 2) >> 5) * 25);
        float lx = axis(0, 0, lo(r, 6)), ly = axis(0, 1, hi(r, 6)), rx = axis(1, 0, lo(r, 9)), ry = axis(1, 1, hi(r, 9));
        if (kind == 0x30 && n >= 49) { // three at once, 5 ms apart
            double[] m = new double[6];
            for (int i = 0; i < 3; i++) for (int k = 0; k < 6; k++) m[k] += s16(r, 13 + i * 12 + k * 2) / 3.0;
            int s = right() ? -1 : 1; // the right one's chip lies upside down. Theirs: X ahead, Y left, Z up
            pose.pulled(s * m[1] / 4096, -m[0] / 4096, s * m[2] / 4096);
            pose.turning(s * m[4] * 0.07, -m[3] * 0.07, s * m[5] * 0.07);
            pose.step(dt, true);
        }
        ready = true;
        if (left()) {
            int k = bit(c, 0x80, Remote.B) | bit(c, 0x40, Remote.A) | bit(c, 1, Remote.ONE) | bit(c, 2, Remote.PLUS) | bit(c, 8, Remote.MINUS) | bit(c, 4, Remote.C) | bit(b, 1 | 0x20, Remote.HOME) | bit(b, 8, Remote.TWO) | bit(c, 0x20, Remote.Z) | bit(c, 0x10, Remote.C);
            say(pose.state(k, true, lx, ly, true, battery));
        } else if (right()) {
            int k = bit(a, 0x80, Remote.B) | bit(a, 0x40 | 8, Remote.A) | bit(a, 4, Remote.ONE) | bit(a, 2, Remote.PLUS) | bit(a, 1, Remote.MINUS) | bit(b, 2 | 0x10, Remote.HOME) | bit(b, 4, Remote.TWO)
                | bit(a, 0x20, paired ? Remote.LEFT : Remote.Z) | bit(a, 0x10, paired ? Remote.RIGHT : Remote.C); // SL and SR: the hotbar, or your other hand
            say(pose.state(k, true, rx, ry, true, battery));
        } else {
            int k = bit(b, 1, SELECT) | bit(b, 2, START) | bit(b, 4, R3) | bit(b, 8, L3) | bit(b, 0x10 | 0x20, HOME) | bit(c, 1, DOWN) | bit(c, 2, UP) | bit(c, 4, RIGHT) | bit(c, 8, LEFT) | bit(c, 0x40, L1) | bit(c, 0x80, L2) | bit(a, 0x40, R1);
            if (product == 0x2019) { // N64: A and B, the C buttons look around, Z is behind
                k |= bit(a, 8, SOUTH) | bit(a, 4, WEST) | bit(a, 0x80, NORTH) | bit(c, 0x80, R2);
                rx = 0; ry = 0;
                if ((a & 2) != 0) ry = 1;
                if ((a & 1) != 0) rx = -1;
                if ((b & 1) != 0) { rx = 1; k &= ~SELECT; }
                if ((a & 0x80) != 0) { ry = -1; k &= ~NORTH; }
            } else k |= bit(a, 4, SOUTH) | bit(a, 8, EAST) | bit(a, 1, WEST) | bit(a, 2, NORTH) | bit(a, 0x80, R2);
            now = pose.state(0, false, 0, 0, true, battery);
            say(new Pad(lx, ly, rx, ry, k));
        }
    }

    private void numbers(byte[] r) {
        int[] v = new int[12];
        for (int i = 0; i < 6; i++) { v[i * 2] = lo(r, 20 + i * 3); v[i * 2 + 1] = hi(r, 20 + i * 3); }
        for (int k = 0; k < 2; k++) { // the left one says how far it goes, its middle, how far back; the right one starts with the middle
            set(0, k, v[2 + k], v[k], v[4 + k]);
            set(1, k, v[6 + k], v[10 + k], v[8 + k]);
        }
    }

    private void set(int stick, int k, int middle, int up, int down) {
        if (middle < 1200 || middle > 2900 || up < 400 || up > 2400 || down < 400 || down > 2400) return;
        mid[stick][k] = middle; more[stick][k] = up; less[stick][k] = down;
    }
}
