package dev.herovr.magic;

import java.util.ArrayList;
import java.util.List;

/**
 * A shape drawn in the air in one go, and how to tell whether you drew it. Shapes are lists of {x, y} with y up. Size,
 * place and speed don't matter; which way up it is does. No Minecraft in here, so it's easy to test.
 */
public final class Pattern {
    private static final int N = 40;
    /** The biggest average miss, in parts of the drawing's size, that still counts. */
    public static final double GOOD = 0.155;

    /** For the book: points along the shape, starting where you'd start. */
    public final double[][] shape;
    private final List<double[][]> ways = new ArrayList<>();
    /** How far off a drawing of this one may be. */
    private double limit = GOOD;

    private Pattern(double[][] shape) {
        this.shape = shape;
        way(shape);
    }

    private void way(double[][] pts) { ways.add(fit(pts)); }

    // ---------------------------------------------------------------- making them

    /** A shape made of straight strokes. Can be drawn from either end if you allow it. */
    public static Pattern strokes(boolean eitherEnd, double... xy) {
        double[][] p = new double[xy.length / 2][];
        for (int i = 0; i < p.length; i++) p[i] = new double[]{xy[i * 2], xy[i * 2 + 1]};
        Pattern out = new Pattern(p);
        if (eitherEnd) out.way(reversed(p));
        return out;
    }

    /** For shapes that look like nothing else: accept sloppier, taller and wider ones. */
    public Pattern forgiving(double limit) {
        for (double w : new double[]{0.65, 1.5}) for (double[][] way : List.copyOf(ways)) {
            double[][] p = new double[way.length][];
            for (int i = 0; i < p.length; i++) p[i] = new double[]{way[i][0] * w, way[i][1]};
            way(p);
        }
        this.limit = limit;
        return this;
    }

    /** A circle, from any starting point, either way round. */
    public static Pattern circle() {
        Pattern out = new Pattern(curve(0, 1, t -> new double[]{Math.sin(t * TAU), Math.cos(t * TAU)}));
        for (int i = 0; i < 16; i++) for (int d = -1; d <= 1; d += 2) {
            double off = i / 16.0, dir = d;
            out.way(curve(0, 1, t -> new double[]{Math.sin((off + dir * t) * TAU), Math.cos((off + dir * t) * TAU)}));
        }
        return out;
    }

    /** A closed shape, from any corner, either way round. Don't repeat the first corner. */
    public static Pattern loop(double... xy) {
        int n = xy.length / 2;
        Pattern out = null;
        for (int from = 0; from < n; from++) {
            double[][] p = new double[n + 1][];
            for (int i = 0; i <= n; i++) { int k = (from + i) % n; p[i] = new double[]{xy[k * 2], xy[k * 2 + 1]}; }
            if (out == null) out = new Pattern(p); else out.way(p);
            out.way(reversed(p));
        }
        return out;
    }

    /** A five-pointed star in one go. */
    public static Pattern star() {
        double[] xy = new double[10];
        for (int i = 0; i < 5; i++) { xy[i * 2] = Math.sin(TAU * i * 2 / 5); xy[i * 2 + 1] = Math.cos(TAU * i * 2 / 5); }
        return loop(xy);
    }

    /** Something a player drew. From either end, and if it ends about where it began, from anywhere along it. */
    public static Pattern own(double[][] shape) {
        Pattern out = new Pattern(shape);
        out.way(reversed(shape));
        double[] a = out.ways.get(0)[0], b = out.ways.get(0)[N - 1];
        if (Math.hypot(a[0] - b[0], a[1] - b[1]) > 0.2) return out;
        int n = 48;
        double[][] round = resample(shape, n);
        for (int from = 3; from < n; from += 3) {
            double[][] p = new double[n + 1][];
            for (int i = 0; i <= n; i++) p[i] = round[(from + i) % n];
            out.way(p);
            out.way(reversed(p));
        }
        return out;
    }

    /** How many bytes a packed drawing has. */
    public static final int PACKED = 96;

    /** A drawing made small enough to save and send: 48 evenly spaced points, the longest side 2 long and the middle at 0. */
    public static byte[] pack(double[][] raw) {
        double[][] p = resample(raw, PACKED / 2);
        double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
        for (double[] q : p) { x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]); }
        double k = 240 / Math.max(1e-9, Math.max(x1 - x0, y1 - y0));
        byte[] out = new byte[PACKED];
        for (int i = 0; i < p.length; i++) { out[i * 2] = (byte) Math.round((p[i][0] - (x0 + x1) / 2) * k); out[i * 2 + 1] = (byte) Math.round((p[i][1] - (y0 + y1) / 2) * k); }
        return out;
    }

    /** x and y from -0.6 to 0.6. */
    public static double[][] unpack(byte[] b) {
        double[][] p = new double[b.length / 2][];
        for (int i = 0; i < p.length; i++) p[i] = new double[]{b[i * 2] / 200.0, b[i * 2 + 1] / 200.0};
        return p;
    }

    /** From the middle outwards, about two turns, either way round. */
    public static Pattern spiral() {
        Pattern out = new Pattern(curve(0.05, 1, t -> new double[]{t * Math.sin(t * 2 * TAU), t * Math.cos(t * 2 * TAU)}));
        for (double turns : new double[]{1.6, 2, 2.5}) for (int i = 0; i < 8; i++) for (int d = -1; d <= 1; d += 2) {
            double off = i / 8.0, dir = d;
            out.way(curve(0.05, 1, t -> new double[]{t * Math.sin((off + dir * t * turns) * TAU), t * Math.cos((off + dir * t * turns) * TAU)}));
        }
        return out;
    }

    /** A sideways 8, from the middle or either end, any way round. */
    public static Pattern infinity() {
        Pattern out = new Pattern(curve(0, 1, t -> new double[]{Math.sin(t * TAU), 0.5 * Math.sin(2 * t * TAU)}));
        for (int i = 0; i < 8; i++) for (int dx = -1; dx <= 1; dx += 2) for (int dy = -1; dy <= 1; dy += 2) {
            double off = i / 8.0, sx = dx, sy = dy;
            out.way(curve(0, 1, t -> new double[]{sx * Math.sin((off + t) * TAU), sy * 0.5 * Math.sin(2 * (off + t) * TAU)}));
        }
        return out;
    }

    private static final double TAU = Math.PI * 2;
    private interface Curve { double[] at(double t); }

    private static double[][] curve(double from, double to, Curve c) {
        double[][] p = new double[65][];
        for (int i = 0; i < p.length; i++) p[i] = c.at(from + (to - from) * i / (p.length - 1));
        return p;
    }

    private static double[][] reversed(double[][] p) {
        double[][] r = new double[p.length][];
        for (int i = 0; i < p.length; i++) r[i] = p[p.length - 1 - i];
        return r;
    }

    // ---------------------------------------------------------------- telling them apart

    public static double length(double[][] p) {
        double l = 0;
        for (int i = 1; i < p.length; i++) l += Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
        return l;
    }

    /** n points evenly spaced along the path. */
    public static double[][] resample(double[][] p, int n) {
        double total = length(p);
        double[][] out = new double[n][];
        int seg = 1;
        double before = 0;
        for (int i = 0; i < n; i++) {
            double want = total * i / (n - 1);
            double len = 0;
            while (seg < p.length && before + (len = Math.hypot(p[seg][0] - p[seg - 1][0], p[seg][1] - p[seg - 1][1])) < want && seg < p.length - 1) {
                before += len;
                seg++;
            }
            double t = len < 1e-9 ? 0 : Math.min(1, (want - before) / len);
            out[i] = new double[]{p[seg - 1][0] + (p[seg][0] - p[seg - 1][0]) * t, p[seg - 1][1] + (p[seg][1] - p[seg - 1][1]) * t};
        }
        return out;
    }

    /** Evenly spaced, middle at 0, longest side 1. */
    private static double[][] fit(double[][] raw) {
        double[][] p = resample(raw, N);
        double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9, mx = 0, my = 0;
        for (double[] q : p) {
            x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]);
            mx += q[0] / N; my += q[1] / N;
        }
        double size = Math.max(1e-9, Math.max(x1 - x0, y1 - y0));
        for (double[] q : p) { q[0] = (q[0] - mx) / size; q[1] = (q[1] - my) / size; }
        return p;
    }

    /** 0 = perfect, over 1 = not this. */
    public double badness(double[][] drawing) { return miss(drawing) / limit; }

    /** How far off a drawing is, on average: 0 = perfect. */
    public double miss(double[][] drawing) {
        if (drawing.length < 2 || length(drawing) < 1e-6) return 1e9;
        double[][] d = fit(drawing);
        double best = 1e9;
        for (double[][] w : ways) {
            double sum = 0;
            for (int i = 0; i < N; i++) sum += Math.hypot(d[i][0] - w[i][0], d[i][1] - w[i][1]);
            best = Math.min(best, sum / N);
        }
        return best;
    }
}
