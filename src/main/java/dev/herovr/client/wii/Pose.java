package dev.herovr.client.wii;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * How something is held and how the hand with it moves, out of a gyro and an accelerometer. Its own axes, whoever makes it:
 * X to its left, Y to its back end, Z out of its buttons; turning goes by the right-hand rule.
 */
final class Pose {
    /** From its own axes to a room with the same ones: X left, Y towards you, Z up. */
    private final Quaterniond held = new Quaterniond();
    private final Vector3d turn = new Vector3d(), pull = new Vector3d(0, 0, 1), thrust = new Vector3d();
    private final double[] bias = new double[3];
    private boolean settled, centred, seen;
    private double centre, seenFor, aimX, aimY;
    volatile boolean recentre;

    /** A new gyro: nothing is known about it. */
    void fresh() { settled = false; quiet = 0; }
    boolean seen() { return seen; }

    /** Degrees a second round its own axes. */
    void turning(double x, double y, double z) {
        double[] d = {x, y, z};
        still(d);
        turn.set(Math.toRadians(x - bias[0]), Math.toRadians(y - bias[1]), Math.toRadians(z - bias[2]));
        if (turn.length() < 0.004) turn.zero();
    }

    void calm() { turn.mul(0.9); }
    /** What its accelerometer says, in g: straight up when it lies still. */
    void pulled(double x, double y, double z) { pull.set(x, y, z); }

    private final double[] sum = new double[3], low = new double[3], high = new double[3];
    private int quiet;
    private long since;

    /** Every gyro says something even when nothing turns. Whenever it lies still for half a second, that is learnt again. */
    private void still(double[] deg) {
        if (quiet == 0) { since = System.nanoTime(); for (int i = 0; i < 3; i++) { sum[i] = 0; low[i] = high[i] = deg[i]; } }
        for (int i = 0; i < 3; i++) { sum[i] += deg[i]; low[i] = Math.min(low[i], deg[i]); high[i] = Math.max(high[i], deg[i]); }
        quiet++;
        for (int i = 0; i < 3; i++) if (high[i] - low[i] > (settled ? 1.6 : 4) || Math.abs(deg[i] - (settled ? bias[i] : 0)) > (settled ? 3 : 25)) { quiet = 0; return; }
        if (quiet < 25 || System.nanoTime() - since < 500_000_000L) return;
        for (int i = 0; i < 3; i++) bias[i] = settled ? bias[i] + 0.4 * (sum[i] / quiet - bias[i]) : sum[i] / quiet;
        settled = true;
        quiet = 0;
        if (!centred && !seen) recentre = true; // the first time it's quiet it probably points at the screen
    }

    /** Time goes on. gyro: is there one, or does only gravity tell something? */
    void step(double dt, boolean gyro) {
        double w = turn.length();
        if (gyro && w > 0) {
            held.mul(about(new Vector3d(turn).div(w), w * dt)).normalize();
            Vector3d r = held.transform(new Vector3d(turn));
            synchronized (this) { // against Z is to the right; up is how far its nose rises
                Vector3d f = held.transform(new Vector3d(0, -1, 0));
                aimX += Math.toDegrees(-r.z) * dt;
                double flat = Math.hypot(f.x, f.y);
                if (flat > 0.05) aimY += Math.toDegrees((r.x * f.y - r.y * f.x) / flat) * dt;
            }
        }
        // up is where gravity says it is, unless you're swinging it
        double g = pull.length(), sure = Math.max(0, 1 - Math.abs(g - 1) * 5);
        if (g > 0.2 && sure > 0) towards(held.transform(new Vector3d(pull)).normalize(), new Vector3d(0, 0, 1), Math.min(1, dt * sure * (gyro ? settled ? 1.2 : 6 : 9)));
        if (!gyro && !seen) { // nothing knows about left and right: straight ahead
            Vector3d f = held.transform(new Vector3d(0, -1, 0));
            if (Math.hypot(f.x, f.y) > 0.3) held.premul(new Quaterniond().rotationZ(Math.atan2(-f.x, -f.y) * Math.min(1, dt * 6)));
        }
        // a punch: what's left without gravity, added up, and forgotten again soon
        Vector3d push = held.transform(new Vector3d(pull)).sub(0, 0, 1);
        if (push.length() < 0.25 || gyro && w > 4.5) push.zero();
        thrust.fma(9.81 * dt, push).mul(Math.exp(-dt / (gyro && w > 4.5 ? 0.05 : 0.2)));
    }

    synchronized double[] turned() { double[] a = {aimX, aimY}; aimX = aimY = 0; return a; }

    private static Quaterniond about(Vector3d axis, double angle) { return new Quaterniond().rotationAxis(angle, axis.x, axis.y, axis.z); }

    /** Turns the whole room a bit so that a gets closer to b. */
    private void towards(Vector3d a, Vector3d b, double k) {
        Vector3d axis = a.cross(b, new Vector3d());
        double s = axis.length();
        if (s < 1e-5) { if (a.dot(b) > 0) return; axis.set(1, 0, 0); } else axis.div(s);
        held.premul(about(axis, Math.atan2(s, a.dot(b)) * k)).normalize();
    }

    /** The sensor bar was seen this many degrees to the left of the middle of its camera, or not at all (NaN). It lies straight ahead, so yaw can't creep away. */
    void bar(double left, double dt, boolean gyro) {
        boolean bar = !Double.isNaN(left);
        seenFor = bar ? seenFor + dt : 0;
        if (!bar) { if (!gyro) seen = false; return; }
        if (seenFor < 0.2) return;
        seen = true;
        Vector3d f = held.transform(new Vector3d(0, -1, 0));
        double off = Math.IEEEremainder(Math.atan2(-f.x, -f.y) - Math.toRadians(left), Math.PI * 2);
        held.premul(new Quaterniond().rotationZ(off * Math.min(1, dt * (gyro ? 0.8 : 12)))).normalize();
    }

    /** All of it for whoever wants to know. */
    Remote.State state(int buttons, boolean stick, float stickX, float stickY, boolean gyro, int battery) {
        Vector3d f = held.transform(new Vector3d(0, -1, 0)), side = held.transform(new Vector3d(1, 0, 0)), w = held.transform(new Vector3d(turn));
        // your forearm is about that long: a turn of the wrist or arm moves your hand sideways
        Vector3d swing = w.cross(new Vector3d(f).mul(0.4), new Vector3d());
        Vector3d v = swing.length() > 0.9 ? swing : thrust;
        double yaw = Math.toDegrees(Math.atan2(-f.x, -f.y));
        if (recentre) { recentre = false; centred = true; centre = yaw; }
        double flat = Math.hypot(f.x, f.y);
        return new Remote.State(gyro || seen ? wrap(yaw - centre) : 0, (float) Math.toDegrees(Math.asin(Math.clamp(f.z, -1, 1))), flat < 0.2 ? 0 : (float) Math.toDegrees(Math.asin(Math.clamp(side.z, -1, 1))),
            -v.x, v.z, -v.y, Math.toDegrees(turn.length()), buttons, stick, stick ? stickX : 0, stick ? stickY : 0, gyro, seen, battery);
    }

    private static float wrap(double d) { d %= 360; return (float) (d > 180 ? d - 360 : d < -180 ? d + 360 : d); }
}
