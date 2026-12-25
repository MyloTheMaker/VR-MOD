package dev.herovr.vr.legacy;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.client.HandButtons;
import dev.herovr.client.VRClientBridge;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.vivecraft.client.VivecraftVRMod;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.VRData;
import org.vivecraft.client_vr.VRState;
import org.vivecraft.client_vr.gameplay.VRPlayer;
import org.vivecraft.client_vr.gameplay.trackers.Tracker;
import org.vivecraft.client_vr.provider.ControllerType;
import org.vivecraft.client_vr.render.RenderPass;
import org.vivecraft.client_vr.render.helpers.RenderHelper;

/** Vivecraft before 1.3 (made for 1.1.14), which has no API: this works with its insides directly. */
public final class LegacyClientBridge implements VRClientBridge {
    private VRPlayer hooked;

    private static ClientDataHolderVR dh() { return ClientDataHolderVR.getInstance(); }

    /** Vivecraft counts hands as 0 = main, 1 = off. */
    private static int controller(Side side) { return (side == Side.LEFT) == dh().vrSettings.reverseHands ? 0 : 1; }
    private static Side side(int controller) { return (controller == 0) == dh().vrSettings.reverseHands ? Side.LEFT : Side.RIGHT; }

    private static Aim aim(VRData.VRDevicePose d) { return d == null ? null : new Aim(d.getPosition(), d.getDirection().normalize()); }

    private static VRData tickData() { return dh().vrPlayer == null ? null : dh().vrPlayer.vrdata_world_pre; }

    static Aim tickHand(Side side) {
        VRData d = tickData();
        return d == null ? null : aim(d.getController(controller(side)));
    }

    /** Vivecraft makes a new list of trackers each time VR starts, so ours goes in whenever that has happened. */
    @Override
    public void tick() {
        VRPlayer now = dh().vrPlayer;
        if (now == hooked) return;
        hooked = now;
        if (now != null) now.registerTracker(new Buttons(Minecraft.getInstance(), dh()));
    }

    @Override public boolean active() { return VRState.vrRunning && tickData() != null; }
    @Override public boolean seated() { return dh().vrSettings.seated; }
    @Override public float worldScale() { return tickData().worldScale; }

    @Override
    public Aim hand(Side side, boolean render) {
        if (!render) return tickHand(side);
        VRData d = dh().vrPlayer.getVRDataWorld();
        return d == null ? null : aim(d.getController(controller(side)));
    }

    @Override public Aim head() { return aim(tickData().hmd); }

    @Override
    public Vec3 velocity(Side side) {
        Vec3 room = dh().vr.controllerHistory[controller(side)].netMovement(0.15); // 3 ticks, in your real room
        VRData d = tickData();
        Vec3 v = room.scale(d.worldScale / 3).yRot((float) Math.toRadians(dh().vrSettings.worldRotation));
        return dev.herovr.client.swing.Tumble.active() ? dev.herovr.client.swing.Tumble.turn(dev.herovr.client.swing.Tumble.at(1), v) : v;
    }

    @Override
    public void rumble(Side side, float seconds, float strength) {
        dh().vr.triggerHapticPulse(ControllerType.values()[controller(side)], seconds, 160f, Math.min(1, strength));
    }

    @Override
    public void turn(float degrees) {
        dh().vrSettings.worldRotation = (dh().vrSettings.worldRotation - degrees) % 360f;
        dh().vr.seatedRot = dh().vrSettings.worldRotation;
    }

    @Override
    public boolean ownEyes() {
        RenderPass p = dh().currentPass;
        return p == RenderPass.LEFT || p == RenderPass.RIGHT || p == RenderPass.CENTER;
    }

    @Override public void toHand(Side side, PoseStack pose) { RenderHelper.setupRenderingAtController(controller(side), pose.last().pose()); }

    @Override
    public void pressed(java.util.function.LongConsumer each) {
        for (var a : dh().vr.getInputActions()) for (var d : a.digitalData) if (d.state && d.activeOrigin != 0) each.accept(d.activeOrigin);
    }

    @Override
    public void testPress(boolean down) {
        dh().vrSettings.seated = false; // this version's pretend headset insists on sitting
        var key = VivecraftVRMod.INSTANCE.keyVRInteract;
        for (ControllerType t : ControllerType.values()) {
            if (!down) key.unpressKey(t); else if (!key.isDown(t)) key.pressKey(t);
        }
    }

    /**
     * Shares Vivecraft's "interact" button. Its own tracker runs just before this one and claims a hand that's reaching
     * into a door, a creature and so on; we only take hands it left alone (except for the wheel, where hands touch).
     */
    private static final class Buttons extends Tracker {
        private final HandButtons[] job = new HandButtons[2];
        private final boolean[] held = new boolean[2], was = new boolean[2];

        Buttons(Minecraft mc, ClientDataHolderVR dh) { super(mc, dh); }

        @Override
        public boolean isActive(LocalPlayer p) {
            return p != null && mc.gameMode != null && mc.screen == null && p.isAlive() && !p.isSleeping() && !dh.vrSettings.seated;
        }

        @Override
        public void reset(LocalPlayer p) { for (int c = 0; c < 2; c++) letGo(c); }

        private void letGo(int c) {
            if (held[c] && job[c] != null) job[c].release(side(c));
            held[c] = was[c] = false;
            job[c] = null;
        }

        @Override
        public void doProcess(LocalPlayer p) {
            var key = VivecraftVRMod.INSTANCE.keyVRInteract;
            var action = dh.vr.getInputAction(key);
            for (int c = 0; c < 2; c++) {
                ControllerType type = ControllerType.values()[c];
                boolean down = key.isDown(type);
                if (held[c] && down) {
                    action.setEnabled(type, true);
                    continue;
                }
                if (held[c]) letGo(c);
                Vec3 at = dh.vrPlayer.vrdata_world_pre.getController(c).getPosition();
                HandButtons found = null;
                for (HandButtons b : HandButtons.values()) {
                    if (dh.interactTracker.isInteractActive(c) && b == HandButtons.POWER) break;
                    if (b.wants(p, side(c), at)) { found = b; break; }
                }
                job[c] = found;
                if (found != null) {
                    action.setEnabled(type, true);
                    if (down && !was[c]) held[c] = found.press(p, side(c));
                }
                was[c] = down;
            }
        }
    }
}
