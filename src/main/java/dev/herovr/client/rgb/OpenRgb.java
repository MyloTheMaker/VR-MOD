package dev.herovr.client.rgb;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Keyboards of nearly every make, through OpenRGB's "SDK Server" (OpenRGBSDK.md, version 0 of its language, which every version still speaks). */
final class OpenRgb implements Lights.Device {
    private static final int COUNT = 0, DATA = 1, NAME = 50, UPDATE = 1050, CUSTOM = 1100, KEYBOARD = 5;

    /** keys: for each light the game's number for that key, or -1. */
    private record Keyboard(int index, String name, int[] keys, int[] spots, byte[] before) {}

    private final Socket socket = new Socket();
    private final DataInputStream in;
    private final OutputStream out;
    private final List<Keyboard> boards = new ArrayList<>();

    OpenRgb(int port) throws IOException {
        try {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 400);
            socket.setSoTimeout(3000);
            socket.setTcpNoDelay(true);
            in = new DataInputStream(socket.getInputStream());
            out = socket.getOutputStream();
            send(0, NAME, "HeroVR\0".getBytes(StandardCharsets.UTF_8));
            send(0, COUNT, new byte[0]);
            int n = ask(COUNT).getInt();
            for (int i = 0; i < Math.min(n, 256); i++) {
                send(i, DATA, new byte[0]);
                Keyboard k = keyboard(i, ask(DATA));
                if (k != null) boards.add(k);
            }
            for (Keyboard k : boards) send(k.index, CUSTOM, new byte[0]);
        } catch (IOException | RuntimeException e) { socket.close(); throw e instanceof IOException x ? x : new IOException(e); }
        if (boards.isEmpty()) { socket.close(); throw new IOException("no keyboard"); }
    }

    private static ByteBuffer bytes(int n) { return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN); }

    private void send(int device, int what, byte[] data) throws IOException {
        out.write(bytes(16 + data.length).put("ORGB".getBytes(StandardCharsets.US_ASCII)).putInt(device).putInt(what).putInt(data.length).put(data).array());
        out.flush();
    }

    private ByteBuffer ask(int what) throws IOException {
        while (true) {
            byte[] head = in.readNBytes(16);
            if (head.length < 16) throw new IOException("OpenRGB hung up");
            ByteBuffer h = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
            if (h.getInt() != 0x4247524F) throw new IOException("that isn't OpenRGB");
            h.getInt();
            int got = h.getInt(), size = h.getInt();
            if (size < 0 || size > 1 << 24) throw new IOException("too much");
            byte[] data = in.readNBytes(size);
            if (data.length < size) throw new IOException("OpenRGB hung up");
            if (got == what) return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        }
    }

    private static String text(ByteBuffer b) {
        byte[] s = new byte[b.getShort() & 0xFFFF];
        b.get(s);
        int n = 0;
        while (n < s.length && s[n] != 0) n++;
        return new String(s, 0, n, StandardCharsets.UTF_8);
    }

    private static void skip(ByteBuffer b, int n) { b.position(b.position() + n); }

    private static Keyboard keyboard(int index, ByteBuffer b) {
        b.getInt(); // how long it is
        int type = b.getInt();
        String name = text(b);
        for (int i = 0; i < 4; i++) text(b); // description, version, serial, location
        int modes = b.getShort() & 0xFFFF;
        b.getInt();
        for (int i = 0; i < modes; i++) { text(b); skip(b, 9 * 4); skip(b, 4 * (b.getShort() & 0xFFFF)); }
        if (type != KEYBOARD) return null;
        int zones = b.getShort() & 0xFFFF, first = 0;
        List<int[]> spots = new ArrayList<>();
        for (int i = 0; i < zones; i++) {
            text(b);
            skip(b, 12);
            int n = b.getInt(), matrix = b.getShort() & 0xFFFF;
            if (matrix >= 8) {
                int h = b.getInt(), w = b.getInt();
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int light = b.getInt(); if (light >= 0) spots.add(new int[]{first + light, y * Board.ROWS / Math.max(1, h), x * Board.COLUMNS / Math.max(1, w)}); }
            }
            first += n;
        }
        int[] keys = new int[b.getShort() & 0xFFFF], where = new int[keys.length];
        for (int i = 0; i < keys.length; i++) { keys[i] = Board.named(text(b)); b.getInt(); where[i] = 3 * Board.COLUMNS + i * Board.COLUMNS / keys.length; }
        for (int[] s : spots) if (s[0] < where.length) where[s[0]] = s[1] * Board.COLUMNS + s[2];
        byte[] before = new byte[4 * (b.getShort() & 0xFFFF)];
        b.get(before);
        return new Keyboard(index, name, keys, where, before);
    }

    @Override public String name() { return String.join(", ", boards.stream().map(Keyboard::name).toList()); }

    private void light(Keyboard k, byte[] colors) throws IOException { send(k.index, UPDATE, bytes(6 + colors.length).putInt(6 + colors.length).putShort((short) (colors.length / 4)).put(colors).array()); }

    @Override
    public void show(Lights.Picture p) throws IOException {
        for (Keyboard k : boards) {
            byte[] c = new byte[4 * k.keys.length];
            for (int i = 0; i < k.keys.length; i++) {
                int rgb = k.keys[i] >= 0 ? p.key(k.keys[i]) : p.spot(k.spots[i] / Board.COLUMNS, k.spots[i] % Board.COLUMNS);
                c[i * 4] = (byte) (rgb >> 16); c[i * 4 + 1] = (byte) (rgb >> 8); c[i * 4 + 2] = (byte) rgb;
            }
            light(k, c);
        }
        if (in.available() > 1 << 16) in.skipNBytes(in.available());
    }

    /** With the colors it had before. */
    @Override
    public void close() {
        try { for (Keyboard k : boards) if (k.before.length == 4 * k.keys.length) light(k, k.before); } catch (IOException ignored) {}
        try { socket.close(); } catch (IOException ignored) {}
    }
}
