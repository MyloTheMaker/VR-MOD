package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroVR;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.vivecraft.api.client.HeldInteractModule;
import org.vivecraft.api.client.VRClientAPI;
import org.vivecraft.api.client.VRRenderingAPI;
import org.vivecraft.api.client.data.RenderPass;
import org.vivecraft.api.data.VRBodyPart;
import org.vivecraft.api.data.VRBodyPartData;
import org.vivecraft.api.data.VRPose;
import org.vivecraft.api.data.VRPoseHistory;
import org.vivecraft.client.VivecraftVRMod;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.provider.ControllerType;

/** Vivecraft 1.3 and newer, through its API. */
final class ModernClientBridge implements VRClientBridge {
    private static VRClientAPI api() { return VRClientAPI.instance(); }

    private static VRBodyPart part(Side side) {
        return (side == Side.LEFT) == api().isLeftHanded() ? VRBodyPart.MAIN_HAND : VRBodyPart.OFF_HAND;
    }

    private static Side side(InteractionHand hand) {
        return (hand == InteractionHand.MAIN_HAND) == api().isLeftHanded() ? Side.LEFT : Side.RIGHT;
    }

    private static Aim of(VRPose pose, VRBodyPart part) {
        VRBodyPartData d = pose == null ? null : pose.getBodyPartData(part);
        return d == null ? null : new Aim(d.getPos(), d.getDir().normalize());
    }

    @Override public boolean active() { return api().isVRActive(); }
    @Override public boolean seated() { return api().isSeated(); }
    @Override public float worldScale() { return api().getWorldScale(); }
    @Override public Aim hand(Side side, boolean render) { return of(render ? api().getWorldRenderPose() : api().getPreTickWorldPose(), part(side)); }
    @Override public Aim head() { return of(api().getPreTickWorldPose(), VRBodyPart.HEAD); }

    @Override
    public Vec3 velocity(Side side) {
        VRPoseHistory h = api().getHistoricalVRPoses();
        if (h == null || h.ticksOfHistory() < 4) return Vec3.ZERO;
        Vec3 v = h.averageVelocity(part(side), 3, true);
        return v == null ? Vec3.ZERO : v;
    }

    @Override public void rumble(Side side, float seconds, float strength) { api().triggerHapticPulse(part(side), seconds, 160f, Math.min(1, strength), 0f); }

    /** The one thing the API can't do yet, so this is Vivecraft's own setting, used the way its minecart turning does. */
    @Override
    public void turn(float degrees) {
        ClientDataHolderVR dh = ClientDataHolderVR.getInstance();
        dh.vrSettings.worldRotation = (dh.vrSettings.worldRotation - degrees) % 360f;
        dh.vr.seatedRot = dh.vrSettings.worldRotation;
    }

    @Override public boolean ownEyes() { return RenderPass.isFirstPerson(VRRenderingAPI.instance().getCurrentRenderPass()); }

    @Override
    public void toHand(Side side, PoseStack pose) {
        VRRenderingAPI.instance().setupRenderingAtHand(part(side) == VRBodyPart.MAIN_HAND ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, pose);
    }

    @Override
    public void pressed(java.util.function.LongConsumer each) {
        for (var a : ClientDataHolderVR.getInstance().vr.getInputActions()) for (var d : a.digitalData) if (d.state && d.activeOrigin != 0) each.accept(d.activeOrigin);
    }

    @Override
    public void testPress(boolean down) {
        var key = VivecraftVRMod.INSTANCE.keyVRInteract;
        for (ControllerType t : ControllerType.values()) if (down) key.pressKey(t); else key.unpressKey(t);
    }

    private static boolean asked;

    @Override
    public void register() {
        api().addClientRegistrationHandler(e -> {
            // Vivecraft asks twice when the game starts straight into a server, and stops on anything it already has
            if (asked) return;
            asked = true;
            e.registerInteractModules(
                new Module(HandButtons.WHEEL_PICK, 100), new Module(HandButtons.WRIST_WHEEL, 400), new Module(HandButtons.CHEST_WHEEL, 450), new Module(HandButtons.POWER, 3000));
        });
    }

    /** priority: lower goes first; Vivecraft's own block interaction is 1500. */
    private record Module(HandButtons job, int priority) implements HeldInteractModule {
        @Override public ResourceLocation getId() { return HeroVR.id(job.name().toLowerCase(java.util.Locale.ROOT)); }
        @Override public int getPriority() { return priority; }
        @Override public boolean swingsArm() { return false; }
        @Override public boolean isActive(LocalPlayer p, InteractionHand hand, Vec3 at) { return job.wants(p, side(hand), at); }
        @Override public boolean onPress(LocalPlayer p, InteractionHand hand) { return job.press(p, side(hand)); }
        @Override public void onRelease(LocalPlayer p, InteractionHand hand) { job.release(side(hand)); }
    }
}
