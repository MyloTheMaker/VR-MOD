package dev.herovr.vr;

import dev.herovr.HeroVR;
import dev.herovr.gear.Side;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;

/**
 * The rest of the mod asks this class about VR and never touches Vivecraft itself, so everything runs the same
 * without it. Works on both client and server, for any player.
 */
public final class VR {
    private VR() {}

    private static boolean available = ModList.get().isLoaded("vivecraft") && hasApi();

    private static boolean hasApi() {
        try {
            Class.forName("org.vivecraft.api.VRAPI", false, VR.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            HeroVR.LOG.warn("This Vivecraft is too old for HeroVR (needs 1.3.5 or newer); VR features are off");
            return false;
        }
    }

    /** Vivecraft is installed (says nothing about whether anyone is in VR). */
    public static boolean available() { return available; }

    static void broken(Throwable t) {
        if (available) HeroVR.LOG.error("Vivecraft's API didn't work as expected; VR features are off", t);
        available = false;
    }

    public static boolean isVR(Player p) {
        if (!available) return false;
        try {
            return VivecraftBridge.isVR(p);
        } catch (Throwable t) {
            broken(t);
            return false;
        }
    }

    /** This player's real hand, or null if they aren't in VR. */
    @Nullable
    public static Aim hand(Player p, Side side) {
        if (!available) return null;
        try {
            return VivecraftBridge.hand(p, side);
        } catch (Throwable t) {
            broken(t);
            return null;
        }
    }

    /** A hand to shoot from: the real one in VR, otherwise beside the eyes, pointing where they look. */
    public static Aim aim(Player p, Side side) {
        Aim vr = hand(p, side);
        if (vr != null) return vr;
        Vec3 look = p.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, p.getYRot() + 90);
        double s = p.getScale();
        return new Aim(p.getEyePosition().add(right.scale(side == Side.RIGHT ? 0.3 * s : -0.3 * s)).add(0, -0.25 * s, 0).add(look.scale(0.4 * s)), look);
    }

    /** Which side of the body a main/off hand is on. Vivecraft's left-handed mode counts. */
    public static Side sideOf(Player p, InteractionHand hand) {
        Side main = Side.of(p.getMainArm());
        if (available) {
            try {
                Boolean left = VivecraftBridge.leftHanded(p);
                if (left != null) main = left ? Side.LEFT : Side.RIGHT;
            } catch (Throwable t) {
                broken(t);
            }
        }
        return hand == InteractionHand.MAIN_HAND ? main : main.opposite();
    }

    public static InteractionHand handOf(Player p, Side side) {
        return sideOf(p, InteractionHand.MAIN_HAND) == side ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }
}
