package dev.herovr.client.anim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A short arm animation, written for the right arm (the left mirrors it). Every key says where things are at that tick;
 * what a key leaves out stays as in the key before. In between it eases.
 *
 * <p>Arms are in degrees as the player model has them: x -90 = straight ahead, -180 = straight up; y negative = inwards;
 * z positive = outwards. First person is {right, up, back} in blocks and {x, y, z} turns in degrees.
 */
public final class Clip {
    /** Which numbers are what in a pose. */
    public static final int ARM = 0, OTHER = 3, LEGS = 6, FP = 8, FP_OTHER = 14, SIZE = 20;

    private record Key(float at, float[] v) {}

    private final List<Key> keys = new ArrayList<>();
    /** Whether the other arm and the legs take part. */
    public boolean both, legs;
    /** Whether the arm follows where the player looks. */
    public boolean aims;
    private float loopFrom = -1;

    public static Clip start() { return new Clip().key(0); }

    public Clip key(float at) {
        keys.add(new Key(at, keys.isEmpty() ? new float[SIZE] : keys.get(keys.size() - 1).v.clone()));
        return this;
    }

    private Clip set(int from, float... v) {
        System.arraycopy(v, 0, keys.get(keys.size() - 1).v, from, v.length);
        return this;
    }

    public Clip arm(float x, float y, float z) { return set(ARM, x, y, z); }
    public Clip other(float x, float y, float z) { both = true; return set(OTHER, x, y, z); }
    public Clip legs(float left, float right) { legs = true; return set(LEGS, left, right); }
    public Clip fp(float right, float up, float back, float rx, float ry, float rz) { return set(FP, right, up, back, rx, ry, rz); }
    public Clip fpOther(float right, float up, float back, float rx, float ry, float rz) { both = true; return set(FP_OTHER, right, up, back, rx, ry, rz); }
    public Clip aims() { aims = true; return this; }
    /** After the last key, go round again from this tick (the key there should match the last one). */
    public Clip loop(float from) { loopFrom = from; return this; }

    public float length() { return keys.get(keys.size() - 1).at; }

    public float[] at(float t) {
        float end = length();
        if (t > end && loopFrom >= 0 && end > loopFrom) t = loopFrom + (t - loopFrom) % (end - loopFrom);
        if (t >= end) return keys.get(keys.size() - 1).v.clone();
        for (int i = 1; i < keys.size(); i++) {
            Key b = keys.get(i);
            if (t > b.at) continue;
            Key a = keys.get(i - 1);
            float k = Math.max(0, (t - a.at) / Math.max(1e-3f, b.at - a.at));
            k = k * k * (3 - 2 * k);
            float[] out = new float[SIZE];
            for (int j = 0; j < SIZE; j++) out[j] = a.v[j] + (b.v[j] - a.v[j]) * k;
            return out;
        }
        return Arrays.copyOf(keys.get(0).v, SIZE);
    }
}
