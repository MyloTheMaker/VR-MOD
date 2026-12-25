package dev.herovr.vr;

import dev.herovr.gear.Side;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/** What {@link VR} needs from Vivecraft, for any player on either side. One implementation per generation of Vivecraft. */
public interface VRBridge {
    boolean isVR(Player p);
    /** Null if they aren't in VR. */
    @Nullable Boolean leftHanded(Player p);
    /** Null if they aren't in VR. */
    @Nullable Aim hand(Player p, Side side);
}
