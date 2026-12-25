package dev.herovr.vr.legacy;

import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.vivecraft.client.VRPlayersClient;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.VRState;

/** Players as your client sees them. Its own class, so a server never loads it. */
final class LegacyOthers {
    private LegacyOthers() {}

    private static boolean me(Player p) { return p == Minecraft.getInstance().player; }

    static boolean isVR(Player p) { return me(p) ? VRState.vrRunning : VRPlayersClient.getInstance().isVRPlayer(p); }

    static Boolean leftHanded(Player p) {
        if (me(p)) return ClientDataHolderVR.getInstance().vrSettings.reverseHands;
        var r = VRPlayersClient.getInstance().getRotationsForPlayer(p.getUUID());
        return r == null ? null : r.reverse;
    }

    static Aim hand(Player p, Side side) {
        if (me(p)) return LegacyClientBridge.tickHand(side);
        var r = VRPlayersClient.getInstance().getRotationsForPlayer(p.getUUID());
        if (r == null) return null;
        boolean main = (side == Side.LEFT) == r.reverse;
        Vec3 pos = main ? r.rightArmPos : r.leftArmPos, dir = main ? r.rightArmRot : r.leftArmRot; // "right" is the main hand here
        return pos == null || dir == null ? null : new Aim(p.position().add(pos), dir.normalize());
    }
}
