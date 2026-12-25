package dev.herovr.client.swing;

import dev.herovr.HeroConfig;
import dev.herovr.client.VRClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Tilting your whole view with a swing, both off by default: a lean towards the web (VR), and flips, where enough speed
 * takes you right over the top. The tilt is one turn of the world around your neck. In VR it goes on everything Vivecraft
 * tracks (head, eyes, hands; see mixin/vive), so your hands stay where you feel them and aim where you see them aim.
 */
public final class Tumble {
    private Tumble() {}

    private static final Vector3f UP = new Vector3f(0, 1, 0);
    private static Quaternionf last = new Quaternionf(), now = new Quaternionf();
    /** While flipping: around what, and how fast (radians per tick). */
    private static final Vector3f axis = new Vector3f(1, 0, 0);
    private static float spin;
    private static boolean active;

    public static boolean active() { return active; }

    /** Upside down, or close to it. */
    public static boolean wild() { return active && up(now).y < 0.3f; }

    private static Vector3f up(Quaternionf q) { return q.transform(new Vector3f(UP)); }

    public static Quaternionf at(float partial) { return partial <= 0 ? last : partial >= 1 ? now : last.slerp(now, partial, new Quaternionf()); }
    public static Vec3 turn(Quaternionf q, Vec3 v) {
        Vector3f r = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Vec3(r.x, r.y, r.z);
    }

    /** Where you really look on a flat screen. (In VR the head already has the tilt.) */
    public static Vec3 look(LocalPlayer p) { return active && !VRClient.active() ? turn(now, p.getLookAngle()) : p.getLookAngle(); }

    public static void clear() { last = new Quaternionf(); now = new Quaternionf(); spin = 0; active = false; }

    /** After the swinging for this tick. pull = the way the webs pull, or null when none is holding you. */
    public static void tick(LocalPlayer p, Vec3 pull) {
        boolean vr = VRClient.active(), flips = HeroConfig.FLIPPING.get(), leans = vr && HeroConfig.VR_TILT.get();
        if (!active && (!flips && !leans || pull == null)) return;
        Vector3f up = up(now), next;
        boolean landed = p.onGround() || p.isInWater() || p.isPassenger();
        float speed = (float) p.getDeltaMovement().length();
        if (pull != null && !landed && (flips || leans)) {
            Vector3f want = new Vector3f((float) pull.x, (float) pull.y, (float) pull.z).normalize();
            float angle = UP.angle(want), most;
            if (flips && (speed > 0.9f || up.y < 0.4f)) most = Mth.PI;
            else most = leans ? HeroConfig.VR_TILT_AMOUNT.get().floatValue() * Mth.DEG_TO_RAD : flips ? 0.5f : 0;
            if (angle > most) want = towards(new Vector3f(UP), want, most);
            next = towards(up, want, Math.min(0.24f, up.angle(want) * 0.28f));
        } else if (flips && !landed && up.y < 0.35f && spin > 0.01f) {
            next = new Quaternionf().rotationAxis(Mth.clamp(spin, 0.17f, 0.3f), axis).transform(new Vector3f(up)); // let go halfway: finish the somersault
        } else {
            next = towards(up, new Vector3f(UP), Math.min(landed ? 0.5f : 0.25f, 0.02f + up.angle(UP) * (landed ? 0.5f : 0.22f)));
        }
        float step = up.angle(next);
        if (step > 1e-4f) {
            Vector3f around = up.cross(next, new Vector3f());
            if (around.lengthSquared() > 1e-9f) {
                around.normalize();
                axis.set(around);
                now = new Quaternionf().rotationAxis(step, around).mul(now).normalize();
            }
        }
        spin += (step - spin) * 0.5f;
        active = true;
        if (pull == null && up(now).angle(UP) < 0.015f) settle(p, vr);
    }

    /** from, moved at most this far (radians) towards to. Straight behind works too. */
    private static Vector3f towards(Vector3f from, Vector3f to, float most) {
        float angle = from.angle(to);
        if (!(angle > 1e-4f)) return new Vector3f(to);
        if (angle <= most) return new Vector3f(to);
        Vector3f around = from.cross(to, new Vector3f());
        if (around.lengthSquared() < 1e-6f) around.set(axis); else around.normalize();
        return new Quaternionf().rotationAxis(most, around).transform(new Vector3f(from));
    }

    /** Upright again. What's left is a turn to the side, which becomes an ordinary one. */
    private static void settle(LocalPlayer p, boolean vr) {
        float left = (float) Math.toDegrees(2 * Math.atan2(now.y, now.w));
        left = Mth.wrapDegrees(left);
        now = new Quaternionf();
        spin = 0;
        if (vr) VRClient.turn(-left);
        else {
            last = new Quaternionf();
            p.setYRot(p.getYRot() - left);
            p.yRotO -= left;
            p.yHeadRot -= left;
            p.yHeadRotO -= left;
        }
        active = false;
        if (vr) closing = true;
    }

    /** One more tick in which the view still glides from the last tilt to none. */
    private static boolean closing;
    public static boolean showing() { return active || closing; }
    /** Before anything asks where your hands are: they're still where the last tick left them. */
    public static void tickStart() { closing = false; last = new Quaternionf(now); }

    /** Flat screen, your own eyes: the camera goes along. */
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (!active || VRClient.active() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        Quaternionf q = new Quaternionf(at((float) e.getPartialTick())).mul(new Quaternionf().rotationYXZ(Mth.PI - e.getYaw() * Mth.DEG_TO_RAD, -e.getPitch() * Mth.DEG_TO_RAD, -e.getRoll() * Mth.DEG_TO_RAD));
        Vector3f a = q.getEulerAnglesYXZ(new Vector3f());
        e.setYaw(180 - a.y * Mth.RAD_TO_DEG);
        e.setPitch(-a.x * Mth.RAD_TO_DEG);
        e.setRoll(-a.z * Mth.RAD_TO_DEG);
    }
}
