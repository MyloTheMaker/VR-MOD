package dev.herovr.client.wii;

import java.io.IOException;
import java.util.zip.CRC32;

/** PlayStation 4 and 5 controllers, by cable or Bluetooth, with their motion, rumble and light. The layouts are Linux's hid-playstation's. */
final class SonyPad extends Reader {
    private final boolean five;
    private boolean air;
    private int count;

    SonyPad(Link link, boolean five) { super(link); this.five = five; }

    @Override public String name() { return five ? "dualsense" : "dualshock4"; }
    @Override public boolean nintendo() { return false; }

    @Override
    protected void hello() {
        // over Bluetooth it only tells everything once it's been asked for its calibration
        try { link.feature(five ? 0x05 : link.usb() ? 0x02 : 0x05, 41); } catch (IOException ignored) {}
    }

    @Override
    protected void take(byte[] r, int n, double dt) {
        int o = u(r, 0) == 1 && n >= 60 ? 1 : five && u(r, 0) == 0x31 && n >= 60 ? 2 : !five && u(r, 0) == 0x11 && n >= 60 ? 3 : -1;
        if (o < 0) { // the short one, without motion
            if (u(r, 0) != 1 || n < 10) return;
            ready = true;
            say(new Pad(stick(r, 1), -stick(r, 2), stick(r, 3), -stick(r, 4), keys(u(r, 5), u(r, 6), u(r, 7))));
            return;
        }
        air = o > 1;
        ready = true;
        int k = five ? o + 7 : o + 4, m = five ? o + 15 : o + 12;
        // theirs: X right, Y up, Z towards you
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = s16(r, m + i * 2);
        pose.pulled(-v[3] / 8192, v[5] / 8192, v[4] / 8192);
        pose.turning(-v[0] / 16.4, v[2] / 16.4, v[1] / 16.4);
        pose.step(dt, true);
        int full = five ? u(r, o + 52) & 15 : u(r, o + 29) & 15;
        now = pose.state(0, false, 0, 0, true, Math.min(100, full * 10 + 5));
        say(new Pad(stick(r, o), -stick(r, o + 1), stick(r, o + 2), -stick(r, o + 3), keys(u(r, k), u(r, k + 1), u(r, k + 2))));
    }

    private static float stick(byte[] r, int i) { float a = unit((u(r, i) - 127.5) / 122); return Math.abs(a) < 0.1f ? 0 : a; }

    static int keys(int a, int b, int c) {
        int h = a & 15;
        return (h == 7 || h == 0 || h == 1 ? UP : 0) | (h >= 1 && h <= 3 ? RIGHT : 0) | (h >= 3 && h <= 5 ? DOWN : 0) | (h >= 5 && h <= 7 ? LEFT : 0)
            | bit(a, 0x10, WEST) | bit(a, 0x20, SOUTH) | bit(a, 0x40, EAST) | bit(a, 0x80, NORTH) | bit(b, 1, L1) | bit(b, 2, R1) | bit(b, 4, L2) | bit(b, 8, R2) | bit(b, 0x10, SELECT) | bit(b, 0x20, START) | bit(b, 0x40, L3) | bit(b, 0x80, R3) | bit(c, 1, HOME) | bit(c, 2, SELECT);
    }

    /** Its light is your gear's color. */
    @Override
    protected void show(boolean buzz) throws IOException {
        byte[] b = new byte[air ? 78 : five ? 63 : 32];
        int o = air ? 3 : 1, power = buzz ? 150 : 0;
        if (five) {
            b[0] = (byte) (air ? 0x31 : 2);
            if (air) { b[1] = (byte) ((count++ & 15) << 4); b[2] = 0x10; }
            b[o] = 3; b[o + 1] = 4; // motors; light
            b[o + 2] = b[o + 3] = (byte) power;
            b[o + 38] = 2; b[o + 41] = 2; // or its own blue stays on
            color(b, o + 44);
        } else {
            b[0] = (byte) (air ? 0x11 : 5);
            if (air) b[1] = (byte) 0xC0;
            b[o] = 3;
            b[o + 3] = b[o + 4] = (byte) power;
            color(b, o + 5);
        }
        if (air) {
            CRC32 c = new CRC32();
            c.update(0xA2);
            c.update(b, 0, 74);
            long v = c.getValue();
            for (int i = 0; i < 4; i++) b[74 + i] = (byte) (v >> 8 * i);
        }
        link.write(b);
    }

    private void color(byte[] b, int at) { b[at] = (byte) (glow >> 16); b[at + 1] = (byte) (glow >> 8); b[at + 2] = (byte) glow; }
}
