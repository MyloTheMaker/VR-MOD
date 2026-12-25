package dev.herovr.vr;

import dev.herovr.gear.Side;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.vivecraft.api.VRAPI;
import org.vivecraft.api.data.VRBodyPartData;
import org.vivecraft.api.data.VRPose;

/** Vivecraft's shared API. Only {@link VR} may touch this class, after checking Vivecraft is there. */
final class VivecraftBridge {
    private VivecraftBridge() {}

    static boolean isVR(Player p) { return VRAPI.instance().isVRPlayer(p); }

    private static VRPose pose(Player p) { return isVR(p) ? VRAPI.instance().getVRPose(p) : null; }

    static Boolean leftHanded(Player p) {
        VRPose pose = pose(p);
        return pose == null ? null : pose.isLeftHanded();
    }

    static Aim hand(Player p, Side side) {
        return of(pose(p), side);
    }

    static Aim of(VRPose pose, Side side) {
        if (pose == null) return null;
        boolean main = (side == Side.LEFT) == pose.isLeftHanded();
        VRBodyPartData d = pose.getHand(main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        return d == null ? null : new Aim(d.getPos(), d.getDir().normalize());
    }
}
