package dev.herovr.vr.legacy;

import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VRBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.vivecraft.server.ServerVRPlayers;
import org.vivecraft.server.ServerVivePlayer;

/** Vivecraft before 1.3 (made for 1.1.14), which has no API: this reads its own records of who is where. */
public final class LegacyBridge implements VRBridge {
    @Override
    public boolean isVR(Player p) {
        return p instanceof ServerPlayer sp ? ServerVRPlayers.isVRPlayer(sp) : p.level().isClientSide && LegacyOthers.isVR(p);
    }

    /** Null unless they're in VR and have told the server where their hands are. */
    private static ServerVivePlayer server(Player p) {
        if (!(p instanceof ServerPlayer sp) || !ServerVRPlayers.isVRPlayer(sp)) return null;
        ServerVivePlayer v = ServerVRPlayers.getVivePlayer(sp);
        return v == null || v.vrPlayerState == null ? null : v;
    }

    @Override
    public Boolean leftHanded(Player p) {
        if (p.level().isClientSide) return isVR(p) ? LegacyOthers.leftHanded(p) : null;
        ServerVivePlayer v = server(p);
        return v == null ? null : v.vrPlayerState.reverseHands();
    }

    @Override
    public Aim hand(Player p, Side side) {
        if (p.level().isClientSide) return isVR(p) ? LegacyOthers.hand(p, side) : null;
        ServerVivePlayer v = server(p);
        if (v == null) return null;
        int c = (side == Side.LEFT) == v.vrPlayerState.reverseHands() ? 0 : 1; // 0 = main hand
        return new Aim(v.getControllerPos(c, p, true), v.getControllerDir(c).normalize());
    }
}
