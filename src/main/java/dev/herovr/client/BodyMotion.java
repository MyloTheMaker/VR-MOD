package dev.herovr.client;

import dev.herovr.HeroConfig;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.Side;
import dev.herovr.vr.VR;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Turning the player with a swing. Everyone's body hangs from their web (feet swinging out), your view turns along the
 * curve, and on a flat screen the camera leans into it. In VR the camera is never tilted, only turned.
 */
public final class BodyMotion {
    private BodyMotion() {}

    private static final class Tilt { Vec3 last = new Vec3(0, 1, 0), now = last; }

    private static final Map<Integer, Tilt> TILTS = new HashMap<>();
    private static float lean, lastLean;

    /** The points a player's web goes through, for that side, or null. */
    public static List<Vec3> line(Player p, Side side) {
        if (p == Minecraft.getInstance().player) return Swing.LINES[side.ordinal()].on() ? Swing.LINES[side.ordinal()].pts : null;
        var m = Swing.OTHERS.get(p.getId());
        return m == null ? null : m.get(side);
    }

    /** Head first: comets all the way, wings halfway. Null when not flying fast. */
    private static Vec3 flying(Player p) {
        dev.herovr.gear.Loadout l = dev.herovr.gear.Loadout.of(p);
        boolean comet = l.isOn(dev.herovr.ability.Abilities.COMET_FLIGHT);
        if (l.isOn(dev.herovr.ability.Abilities.JET_FLIGHT) && !p.onGround() && !p.isInWater()) { // leaning into it
            Vec3 go = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo);
            return go.length() < 0.12 ? null : go.scale(Math.min(1.2, 0.75 / go.length())).scale(Math.min(1, go.length() * 1.6)).add(0, 1, 0);
        }
        if (p.onGround() || p.isInWater() || p.getAbilities().flying || !comet && !l.isOn(dev.herovr.ability.Abilities.BLAZE_GLIDE)) return null;
        Vec3 v = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
        if (v.length() < 0.35) return null;
        double k = comet ? Math.clamp((v.length() - 0.35) * 2, 0, 1) : 0.75;
        Vec3 want = v.normalize().scale(k).add(0, comet ? 1.05 - k : 0.45, 0);
        return want.y < 0.12 ? new Vec3(want.x, 0.12, want.z) : want;
    }

    static void tick(Minecraft mc) {
        for (Player p : mc.level.players()) {
            Vec3 pull = Vec3.ZERO;
            for (Side s : Side.values()) {
                var pts = line(p, s);
                if (pts != null) pull = pull.add(pts.get(pts.size() - 1).subtract(p.getEyePosition()).normalize());
            }
            Tilt t = TILTS.get(p.getId());
            boolean on = pull.lengthSqr() > 0.01 && !p.onGround();
            Vec3 fly = flying(p);
            if (t == null) {
                if (!on && fly == null) continue;
                TILTS.put(p.getId(), t = new Tilt());
            }
            Vec3 want = new Vec3(0, 1, 0);
            if (on) want = pull.normalize().y < 0 ? pull.normalize() : pull.normalize().add(0, 0.35, 0); // never quite flat, unless you're going over the top
            else if (fly != null) want = fly;
            t.last = t.now;
            Vec3 next = t.now.lerp(want.normalize(), 0.25);
            t.now = next.lengthSqr() < 1e-3 ? new Vec3(0, 1, 0) : next.normalize();
        }
        for (Iterator<Map.Entry<Integer, Tilt>> it = TILTS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!(mc.level.getEntity(e.getKey()) instanceof Player) || (e.getValue().now.y > 0.9999 && e.getValue().last.y > 0.9999)) it.remove();
        }

        LocalPlayer me = mc.player;
        lastLean = lean;
        Tilt mine = TILTS.get(me.getId());
        double side = 0;
        if (mine != null) side = mine.now.dot(Vec3.directionFromRotation(0, me.getYRot() + 90));
        lean += ((float) side * 16f + Swing.turnRate * 1.2f - lean) * 0.3f;

        if (VRClient.active()) {
            float t = Swing.turnRate * HeroConfig.VR_SWING_TURN.get().floatValue();
            if (Math.abs(t) > 0.05f) VRClient.turn(t);
        }
    }

    /** Which way is up for this player's body right now, or null for just up. */
    public static Quaternionf tilt(Player p, float partial) {
        Tilt t = TILTS.get(p.getId());
        if (t == null || VR.isVR(p)) return null; // a VR player's body follows their real one
        Vec3 up = t.last.lerp(t.now, partial);
        return new Quaternionf().rotationTo(0, 1, 0, (float) up.x, (float) up.y, (float) up.z);
    }

    /** Flat screen: turn the view a little every frame, so it's smooth. */
    static void frame(Minecraft mc, float ticks) {
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused() || mc.screen != null || VRClient.active() || dev.herovr.client.magic.Drawing.steady()) return;
        float d = Swing.turnRate * HeroConfig.SWING_TURN.get().floatValue() * Math.min(ticks, 2);
        if (Math.abs(d) < 1e-3) return;
        p.setYRot(p.getYRot() + d);
        p.yRotO += d;
        p.yHeadRot += d;
        p.yHeadRotO += d;
    }

    static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (VRClient.active() || Minecraft.getInstance().player == null || e.getCamera().getEntity() != Minecraft.getInstance().player) return;
        if (dev.herovr.client.magic.Drawing.steady() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            e.setYaw(dev.herovr.client.magic.Drawing.yaw());
            e.setPitch(dev.herovr.client.magic.Drawing.pitch());
        }
        if (dev.herovr.client.swing.Tumble.active()) { dev.herovr.client.swing.Tumble.camera(e); return; }
        float l = Mth.lerp((float) e.getPartialTick(), lastLean, lean) * HeroConfig.CAMERA_LEAN.get().floatValue();
        if (Math.abs(l) > 0.02f) e.setRoll(e.getRoll() + l);
    }

    static void clear() { TILTS.clear(); lean = lastLean = 0; }
}
