package dev.herovr.client;

import dev.herovr.HeroConfig;
import dev.herovr.client.wii.Wii;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Hands that really move: a headset's, or Wii Remotes on a flat screen. */
public final class Hands {
    private Hands() {}

    /** Do powers want their real move? */
    static boolean moves() { return VRClient.standing() ? HeroConfig.VR_MOTIONS.get() : Wii.playing() && HeroConfig.WII_MOTIONS.get(); }

    public static boolean moving() { return moves(); }

    private static LocalPlayer me() { return Minecraft.getInstance().player; }
    static Aim hand(Side side) { return VRClient.active() || me() == null ? VRClient.hand(side) : Wii.hand(me(), side, 1); }
    static Aim head() { return VRClient.active() || me() == null ? VRClient.head() : new Aim(me().getEyePosition(), Vec3.directionFromRotation(0, me().getYRot())); }
    static Vec3 velocity(Side side) { return VRClient.active() || me() == null ? VRClient.handVelocity(side) : Wii.velocity(me(), side); }
}
