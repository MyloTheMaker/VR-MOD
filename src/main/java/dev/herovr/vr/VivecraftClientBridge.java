package dev.herovr.vr;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.client.PowerInput;
import dev.herovr.client.wheel.VrWheel;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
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
import org.vivecraft.client_vr.ClientDataHolderVR;

/** Vivecraft's client API. Only VRClient may touch this class, after checking Vivecraft is there. */
public final class VivecraftClientBridge {
    private VivecraftClientBridge() {}

    private static VRClientAPI api() { return VRClientAPI.instance(); }

    public static boolean active() { return api().isVRActive(); }
    public static boolean seated() { return api().isSeated(); }
    public static float worldScale() { return api().getWorldScale(); }

    private static VRBodyPart part(Side side) {
        return (side == Side.LEFT) == api().isLeftHanded() ? VRBodyPart.MAIN_HAND : VRBodyPart.OFF_HAND;
    }

    private static Side side(InteractionHand hand) {
        return (hand == InteractionHand.MAIN_HAND) == api().isLeftHanded() ? Side.LEFT : Side.RIGHT;
    }

    private static InteractionHand hand(Side side) {
        return part(side) == VRBodyPart.MAIN_HAND ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    private static Aim of(VRPose pose, VRBodyPart part) {
        VRBodyPartData d = pose == null ? null : pose.getBodyPartData(part);
        return d == null ? null : new Aim(d.getPos(), d.getDir().normalize());
    }

    public static Aim hand(Side side, boolean render) {
        return of(render ? api().getWorldRenderPose() : api().getPreTickWorldPose(), part(side));
    }

    public static Aim head() { return of(api().getPreTickWorldPose(), VRBodyPart.HEAD); }

    public static Vec3 velocity(Side side) {
        VRPoseHistory h = api().getHistoricalVRPoses();
        if (h == null || h.ticksOfHistory() < 4) return Vec3.ZERO;
        Vec3 v = h.averageVelocity(part(side), 3, true);
        return v == null ? Vec3.ZERO : v;
    }

    public static void rumble(Side side, float seconds, float strength) {
        api().triggerHapticPulse(part(side), seconds, 160f, Math.min(1, strength), 0f);
    }

    /** The one thing the API can't do yet, so this is Vivecraft's own setting, used the way its minecart turning does. */
    public static void turn(float degrees) {
        ClientDataHolderVR dh = ClientDataHolderVR.getInstance();
        dh.vrSettings.worldRotation = (dh.vrSettings.worldRotation - degrees) % 360f;
        dh.vr.seatedRot = dh.vrSettings.worldRotation;
    }

    public static boolean ownEyes() { return RenderPass.isFirstPerson(VRRenderingAPI.instance().getCurrentRenderPass()); }

    public static void toHand(Side side, PoseStack pose) { VRRenderingAPI.instance().setupRenderingAtHand(hand(side), pose); }

    // ---------------------------------------------------------------- controller buttons

    /**
     * Vivecraft gives each hand its own "interact" button (trigger or grip), but only while something wants it. These
     * three want it: your other wrist (opens the wheel), a shield on your back (grab it), and otherwise the power on
     * that hand. Real blocks and creatures you reach into come before the power, so doors and chests still work.
     */
    public static void register() {
        api().addClientRegistrationHandler(e -> e.registerInteractModules(new WristWheel(), new BackGrab(), new Power()));
    }

    private abstract static class Module implements HeldInteractModule {
        private final ResourceLocation id;
        private final int priority;
        Module(String id, int priority) { this.id = HeroVR.id(id); this.priority = priority; }
        @Override public ResourceLocation getId() { return id; }
        @Override public int getPriority() { return priority; }
        @Override public boolean swingsArm() { return false; }
    }

    private static final class WristWheel extends Module {
        WristWheel() { super("wrist_wheel", 400); }

        @Override
        public boolean isActive(LocalPlayer p, InteractionHand hand, Vec3 at) {
            if (Loadout.of(p).isBare()) return false;
            Aim other = VivecraftClientBridge.hand(side(hand).opposite(), false);
            if (other == null) return false;
            float s = worldScale();
            Vec3 wrist = other.pos().subtract(other.dir().scale(0.12 * s));
            return wrist.distanceTo(at) < 0.13 * s;
        }

        @Override
        public boolean onPress(LocalPlayer p, InteractionHand hand) {
            return VrWheel.open(side(hand), side(hand).opposite());
        }

        @Override
        public void onRelease(LocalPlayer p, InteractionHand hand) { VrWheel.close(true); }
    }

    private static final class BackGrab extends Module {
        BackGrab() { super("back_grab", 450); }

        @Override
        public boolean isActive(LocalPlayer p, InteractionHand hand, Vec3 at) {
            Loadout l = Loadout.of(p);
            if (!l.powers() || !p.getItemInHand(hand).isEmpty() || !l.provides(Abilities.SHIELD_THROW, side(hand)) || l.isOn(Abilities.SHIELD_THROW)) return false;
            Aim head = head();
            if (head == null) return false;
            float s = worldScale();
            Vec3 to = at.subtract(head.pos());
            Vec3 fwd = new Vec3(head.dir().x, 0, head.dir().z);
            return fwd.lengthSqr() > 1e-4 && to.length() < 0.5 * s && to.y > -0.4 * s && to.dot(fwd.normalize()) < -0.03 * s;
        }

        @Override
        public boolean onPress(LocalPlayer p, InteractionHand hand) {
            PowerInput.vrPress(side(hand), Abilities.SHIELD_THROW);
            return true;
        }

        @Override
        public void onRelease(LocalPlayer p, InteractionHand hand) { PowerInput.vrRelease(side(hand)); }
    }

    private static final class Power extends Module {
        Power() { super("power", 3000); }

        @Override
        public boolean isActive(LocalPlayer p, InteractionHand hand, Vec3 at) {
            Loadout l = Loadout.of(p);
            return l.powers() && p.getItemInHand(hand).isEmpty() && l.selected(side(hand)) != null && !p.isSpectator();
        }

        @Override
        public boolean onPress(LocalPlayer p, InteractionHand hand) {
            PowerInput.vrPress(side(hand), null);
            return true;
        }

        @Override
        public void onRelease(LocalPlayer p, InteractionHand hand) { PowerInput.vrRelease(side(hand)); }
    }
}
