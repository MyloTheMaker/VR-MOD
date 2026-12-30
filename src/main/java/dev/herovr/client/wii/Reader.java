package dev.herovr.client.wii;

import java.io.IOException;

/** A controller that just keeps talking: subclasses say how to greet it and what its reports mean. */
abstract class Reader extends Held {
    private final byte[] in = new byte[1024];
    private long then;

    Reader(Link link) { super(link); }

    protected void hello() throws IOException {}
    /** One report, n bytes long. dt: seconds since the last one. */
    protected abstract void take(byte[] b, int n, double dt) throws IOException;
    /** Now and then, and right after each report. */
    protected void later(long t) throws IOException {}
    /** Makes it buzz, or stops that, and sets its lights. */
    protected void show(boolean buzz) throws IOException {}

    @Override
    protected void run() throws IOException {
        long heard = System.nanoTime();
        boolean buzzing = false;
        int lit = -1, color = -1;
        hello();
        while (open) {
            int n = link.read(in, 20);
            long t = System.nanoTime();
            if (n > 0) {
                heard = t;
                take(in, n, then == 0 ? 0.008 : Math.clamp((t - then) / 1e9, 0.0005, 0.05));
                then = t;
            } else if (t - heard > 6_000_000_000L) throw new IOException("nothing more came");
            later(t);
            boolean buzz = t < rumbleUntil;
            if (ready && (buzz != buzzing || lit != leds || color != glow)) { buzzing = buzz; lit = leds; color = glow; show(buzz); }
        }
    }

    @Override protected void bye() throws IOException { show(false); }
}
