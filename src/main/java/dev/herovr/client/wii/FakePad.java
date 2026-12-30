package dev.herovr.client.wii;

import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/** Any other controller, made up for checking: it says the same report again and again, and keeps what it was told. */
public final class FakePad implements Link {
    public volatile byte[] report;
    public final List<byte[]> told = new CopyOnWriteArrayList<>();
    /** What it answers to something, or null. */
    public Function<byte[], byte[]> answer = b -> null;
    public boolean usb = true;
    private final ArrayDeque<byte[]> out = new ArrayDeque<>();

    @Override public int read(byte[] into, int ms) {
        try { Thread.sleep(Math.min(ms, 8)); } catch (InterruptedException ignored) {}
        byte[] b;
        synchronized (out) { b = out.poll(); }
        if (b == null) b = report;
        if (b == null) return 0;
        System.arraycopy(b, 0, into, 0, b.length);
        return b.length;
    }

    @Override public void write(byte[] b) { told.add(b.clone()); byte[] a = answer.apply(b); if (a != null) synchronized (out) { out.add(a); } }
    @Override public void wake(byte[] b) { write(b); }
    @Override public boolean usb() { return usb; }
    @Override public String id() { return "fake pad"; }
    @Override public void close() {}

    /** Puts 16 bits somewhere, low byte first. */
    public static void put(byte[] b, int at, int... v) { for (int i = 0; i < v.length; i++) { b[at + i * 2] = (byte) v[i]; b[at + 1 + i * 2] = (byte) (v[i] >> 8); } }
    /** The controller for these numbers, as if it had been found. */
    public Held as(int vendor, int product) { return Kinds.of(new Kinds.Found("fake pad", vendor, product, usb), this); }
}
