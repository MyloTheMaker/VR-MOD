package dev.herovr.vr;

import dev.herovr.gear.Side;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.vivecraft.api.VRAPI;
import org.vivecraft.api.data.VRBodyPartData;
import org.vivecraft.api.data.VRPose;

/** Vivecraft 1.3 and newer, through its API. */
final class ModernBridge implements VRBridge {
    @Override public boolean isVR(Player p) { return VRAPI.instance().isVRPlayer(p); }

    private VRPose pose(Player p) { return isVR(p) ? VRAPI.instance().getVRPose(p) : null; }

    @Override
    public Boolean leftHanded(Player p) {
        VRPose pose = pose(p);
        return pose == null ? null : pose.isLeftHanded();
    }

    @Override
    public Aim hand(Player p, Side side) {
        VRPose pose = pose(p);
        if (pose == null) return null;
        boolean main = (side == Side.LEFT) == pose.isLeftHanded();
        VRBodyPartData d = pose.getHand(main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        return d == null ? null : new Aim(d.getPos(), d.getDir().normalize());
    }
}
