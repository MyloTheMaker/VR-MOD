package dev.herovr.client.swing;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.function.Supplier;

/** For the mixins into Vivecraft (one per version): what a tracked place turns into while you're tilted. */
public final class VrTilt {
    private VrTilt() {}

    private static boolean raw;

    /** Which of Vivecraft's sets of places this is: 0 = start of the tick, 1 = end, 2 = this frame, anything else = leave it alone. */
    public static Quaternionf of(int which) {
        if (raw || !Tumble.showing()) return null;
        return switch (which) {
            case 0 -> Tumble.at(0);
            case 1 -> Tumble.at(1);
            case 2 -> Tumble.at(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            default -> null;
        };
    }

    /** Turned around the neck, which stays where it was (so tilting never moves you). */
    public static Vec3 around(Quaternionf q, Vec3 pos, Supplier<Vec3> neck) {
        raw = true;
        Vec3 c;
        try { c = neck.get(); } finally { raw = false; }
        return c.add(Tumble.turn(q, pos.subtract(c)));
    }
}
