package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.world.phys.Vec3;

/** What {@link VRClient} needs from Vivecraft, for yourself. One implementation per generation of Vivecraft. */
public interface VRClientBridge {
    /** While mods load. */
    default void register() {}
    /** Every tick, before anything else. */
    default void tick() {}
    boolean active();
    boolean seated();
    float worldScale();
    /** render = smoothed for this frame, otherwise this tick's. */
    Aim hand(Side side, boolean render);
    Aim head();
    Vec3 velocity(Side side);
    void rumble(Side side, float seconds, float strength);
    void turn(float degrees);
    boolean ownEyes();
    void toHand(Side side, PoseStack pose);
    /** Hands over SteamVR's handle of every part of a controller that is pressed right now. */
    void pressed(java.util.function.LongConsumer each);
    /** For the in-game check: act as if both hands' interact buttons go down or up. */
    void testPress(boolean down);
}
