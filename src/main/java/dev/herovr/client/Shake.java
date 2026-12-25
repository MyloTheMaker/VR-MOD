package dev.herovr.client;

import dev.herovr.HeroConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** The camera shakes a little with big hits. Never in VR: there you get rumble instead. */
final class Shake {
    private Shake() {}

    private static float now, last;

    static void add(float v) { now = Math.min(1.2f, now + v); }

    /** Something big over there. */
    static void at(Vec3 where, float v) {
        var p = Minecraft.getInstance().player;
        if (p != null) add(v * (float) Math.max(0, 1 - p.position().distanceTo(where) / 24));
    }

    static void tick() { last = now; now *= 0.78f; if (now < 0.01f) now = 0; }
    static void clear() { now = last = 0; }

    static void camera(ViewportEvent.ComputeCameraAngles e) {
        var p = Minecraft.getInstance().player;
        if (p == null || VRClient.active() || last <= 0.01f && now <= 0.01f) return;
        double t = p.tickCount + e.getPartialTick(), k = (last + (now - last) * e.getPartialTick()) * HeroConfig.SHAKE.get() * 2.2;
        e.setPitch(e.getPitch() + (float) (Math.sin(t * 2.9) * k));
        e.setYaw(e.getYaw() + (float) (Math.sin(t * 3.7 + 1) * k));
        e.setRoll(e.getRoll() + (float) (Math.sin(t * 2.3 + 2) * k * 0.8));
    }
}
