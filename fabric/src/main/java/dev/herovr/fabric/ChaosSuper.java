package dev.herovr.fabric;

import dev.herovr.HeroVR;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * ChaosSuper gives everyone momentum: it undoes air drag and carries your speed along, just as our swinging does. Both at
 * once made you faster every tick, without end. So while one of our powers moves you, ChaosSuper's movement waits, and
 * whatever it does to your speed anyway doesn't count. Once you land it carries on from the speed you have then.
 *
 * Every client tick goes: {@link #before}, everybody else's listeners (ChaosSuper's), {@link #after}, ours, {@link #moved}.
 */
final class ChaosSuper {
    private ChaosSuper() {}

    private static final boolean HERE = FabricLoader.getInstance().isModLoaded("chaossuper") && !Boolean.getBoolean("herovr.nochaoscompat");
    /** For the in-game check: writes down every tick's speed. */
    private static final boolean TRACE = Boolean.getBoolean("herovr.trace");
    /** After a power's last push, this long in the air. */
    private static final int HOLD = 8;

    private static MethodHandle lock;
    private static boolean looked;
    private static int ours;

    private static boolean held;
    private static Vec3 speed = Vec3.ZERO;
    private static float forward, sideways, fell;

    /** SuperMovement.lock(1): "hand control over for a moment". It then forgets the momentum it was carrying. */
    private static void handOver() {
        if (!looked) {
            looked = true;
            try {
                lock = MethodHandles.publicLookup().findStatic(Class.forName("dev.chaossuper.client.SuperMovement"), "lock", MethodType.methodType(void.class, int.class));
            } catch (ReflectiveOperationException e) {
                HeroVR.LOG.warn("This version of ChaosSuper can't hand over movement; only its speed is overridden", e);
            }
        }
        if (lock == null) return;
        try { lock.invokeExact(1); } catch (Throwable t) { HeroVR.LOG.warn("ChaosSuper didn't hand over movement", t); lock = null; }
    }

    static void before(Minecraft mc, boolean start) {
        LocalPlayer p = mc.player;
        held = false;
        if (p == null || mc.isPaused()) { ours = 0; return; }
        speed = p.getDeltaMovement();
        if (!HERE || ours <= 0) return;
        if (start && p.onGround() && ours < HOLD) { ours = 0; return; } // landed: all yours
        held = true;
        forward = p.input.forwardImpulse;
        sideways = p.input.leftImpulse;
        fell = p.fallDistance;
        // nothing to start a wall run or a skydive with
        p.input.forwardImpulse = p.input.leftImpulse = 0;
        p.fallDistance = 0;
        if (start) handOver();
    }

    static void after(Minecraft mc, boolean start) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        if (TRACE && start) HeroVR.LOG.info("trace {} in {} others {} ours {}", p.tickCount, String.format("%.3f", speed.horizontalDistance()), String.format("%.3f", p.getDeltaMovement().horizontalDistance()), ours);
        if (held) {
            held = false;
            p.setDeltaMovement(speed);
            p.input.forwardImpulse = forward;
            p.input.leftImpulse = sideways;
            p.fallDistance = fell;
        }
        speed = p.getDeltaMovement();
    }

    /** Did one of our powers move you just now? */
    static void moved(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (p.getDeltaMovement().distanceToSqr(speed) > 1e-8) ours = HOLD; else if (ours > 0) ours--;
    }
}
