package dev.herovr.ability;

import net.minecraft.world.phys.Vec3;

/** How a repulsor blast throws you: the opposite way from where the palm points. Used by both sides, so they agree. */
public final class Recoil {
    private Recoil() {}

    /** Pointing down, behind you or out to the side launches you; pointing ahead (at an enemy, say) is only a small kick. */
    public static boolean launches(Vec3 look, Vec3 aim) { return aim.y < -0.5 || look.dot(aim) < 0.5; }

    /** charge: 0 to 1. */
    public static Vec3 push(Vec3 look, Vec3 aim, float charge) {
        return aim.scale(launches(look, aim) ? -(0.55 + 1.35 * charge) : -0.2 * charge);
    }
}
