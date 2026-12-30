package dev.herovr.client.wii;

import java.io.IOException;

/** Older ones that have to be read directly. */
final class OtherPads {
    private OtherPads() {}

    /** The first GameCube controller in Nintendo's adapter. It says nothing until it's sent a 0x13. */
    static final class Cube extends Reader {
        private int[] zero;

        Cube(Link link) { super(link); }

        @Override public String name() { return "gamecube"; }
        @Override public boolean nintendo() { return false; } // its big A is "yes" and sits where others have the lowest
        @Override protected void hello() throws IOException { link.write(new byte[]{0x13}); }
        @Override protected void show(boolean buzz) throws IOException { byte[] b = new byte[5]; b[0] = 0x11; b[1 + port] = (byte) (buzz ? 1 : 0); link.write(b); }

        private int port;

        private static float stick(int v, int z) { float a = unit((v - (z > 90 && z < 166 ? z : 128)) / 85.0); return Math.abs(a) < 0.12f ? 0 : a; }

        @Override
        protected void take(byte[] r, int n, double dt) {
            if (u(r, 0) != 0x21 || n < 37) return;
            ready = true;
            for (int i = 0; i < 4; i++) {
                int o = 1 + i * 9;
                if ((u(r, o) & 0x30) == 0) { if (i == port) zero = null; continue; }
                int[] v = new int[6];
                for (int k = 0; k < 6; k++) v[k] = u(r, o + 3 + k);
                if (zero == null) { zero = v; port = i; }
                if (i != port) continue;
                int a = u(r, o + 1), b = u(r, o + 2);
                int k = bit(a, 1, SOUTH) | bit(a, 2, WEST) | bit(a, 4, EAST) | bit(a, 8, NORTH) | bit(a, 16, LEFT) | bit(a, 32, RIGHT) | bit(a, 64, DOWN) | bit(a, 128, UP) | bit(b, 1, START) | bit(b, 2, R1);
                if ((b & 4) != 0 || v[5] - zero[5] > 110) k |= R2;
                if ((b & 8) != 0 || v[4] - zero[4] > 110) k |= L2;
                say(new Pad(stick(v[0], zero[0]), stick(v[1], zero[1]), stick(v[2], zero[2]), stick(v[3], zero[3]), k));
                return;
            }
            say(Pad.NOTHING);
        }
    }

    /** The PlayStation 3 controller on a cable. It stays silent until somebody sends it this. */
    static final class Three extends Reader {
        Three(Link link) { super(link); }

        @Override public String name() { return "dualshock3"; }
        @Override public boolean nintendo() { return false; }
        @Override protected void hello() throws IOException { link.wake(new byte[]{(byte) 0xF4, 0x42, 0x0C, 0, 0}); }

        @Override
        protected void take(byte[] r, int n, double dt) {
            if (u(r, 0) != 1 || n < 10) return;
            ready = true;
            int a = u(r, 2), b = u(r, 3);
            say(new Pad(stick(r, 6), -stick(r, 7), stick(r, 8), -stick(r, 9), bit(a, 1, SELECT) | bit(a, 2, L3) | bit(a, 4, R3) | bit(a, 8, START) | bit(a, 16, UP) | bit(a, 32, RIGHT) | bit(a, 64, DOWN) | bit(a, 128, LEFT)
                | bit(b, 1, L2) | bit(b, 2, R2) | bit(b, 4, L1) | bit(b, 8, R1) | bit(b, 16, NORTH) | bit(b, 32, EAST) | bit(b, 64, SOUTH) | bit(b, 128, WEST) | bit(u(r, 4), 1, HOME)));
        }

        private static float stick(byte[] r, int i) { float a = unit((u(r, i) - 128) / 122.0); return Math.abs(a) < 0.12f ? 0 : a; }
    }
}
