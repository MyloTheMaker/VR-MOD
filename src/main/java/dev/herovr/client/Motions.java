package dev.herovr.client;

import dev.herovr.HeroConfig;
import dev.herovr.ability.Ability;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import dev.herovr.vr.Motion;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** VR: a power that wants a real move waits here, with its button held, until your hand makes it. Hold on and do it again for another. */
final class Motions {
    private Motions() {}

    private static final Ability[] ARMED = new Ability[2];
    private static final int[] SLOT = new int[2], AGE = new int[2];
    /** The hand has to calm down between two moves. */
    private static final boolean[] CALM = new boolean[2];
    /** Where it last pointed before it started moving. */
    private static final Aim[] STEADY = new Aim[2];

    static boolean wants(Ability a) { return Hands.moves() && Motion.of(a) != null; }

    static void arm(LocalPlayer p, Side side, Ability a, int slot) {
        int i = side.ordinal();
        ARMED[i] = a;
        VRClient.trace("armed " + a.id);
        SLOT[i] = slot;
        AGE[i] = 0;
        CALM[i] = true;
        STEADY[i] = Hands.hand(side);
        VRClient.rumble(side, 0.05f, 0.35f);
    }

    static void clear() { ARMED[0] = ARMED[1] = null; }

    /** Is this button's power waiting for its move? */
    static boolean waiting(Side side) { return ARMED[side.ordinal()] != null; }

    static void tick(LocalPlayer p, Side side, boolean[] down) {
        int i = side.ordinal();
        Ability a = ARMED[i];
        if (a == null) return;
        Aim hand = Hands.hand(side), head = Hands.head();
        if (!down[SLOT[i]] || hand == null || head == null || !wants(a) || !dev.herovr.gear.Loadout.of(p).provides(a, side)) { ARMED[i] = null; return; }
        if (a == dev.herovr.ability.Abilities.HAMMER_THROW && dev.herovr.gear.Loadout.of(p).isOn(a)) { CALM[i] = false; return; } // it's out there: hold your hand out
        Motion m = Motion.of(a);
        Vec3 v = Hands.velocity(side).scale(1 / VRClient.worldScale());
        boolean lips = m == Motion.MOUTH && (VRClient.active() ? Motion.atMouth(head.pos(), head.dir(), hand.pos(), VRClient.worldScale()) : hand.dir().y > 0.75); // a remote can't tell where it is, only that it's held up
        if (m == Motion.MOUTH ? !lips : v.length() < Motion.SPEED * 0.55) { CALM[i] = true; if (VRClient.active() || !m.before) STEADY[i] = hand; } // a remote points elsewhere as soon as you lift it, so there it's where you pressed
        if (++AGE[i] % 3 == 0) VRClient.rumble(side, 0.03f, 0.12f);
        if (AGE[i] == 9 || AGE[i] % 40 == 39) p.displayClientMessage(Component.translatable("motion.herovr.do", m.label(), a.displayName()), true);
        if (m != Motion.MOUTH) mark(p, m.before ? STEADY[i] : hand, dev.herovr.gear.GearItem.glow(dev.herovr.gear.Loadout.of(p), dev.herovr.gear.GearSlot.wrist(side), 0x9FE8FF));
        if (AGE[i] % 5 == 0) VRClient.trace(m + " v " + v + " hand " + hand.dir() + " calm " + CALM[i]);
        if (!CALM[i] || !lips && !m.made(v, hand.dir(), head.dir())) return;
        CALM[i] = false;
        AGE[i] = 10;
        Vec3 dir = m.before && STEADY[i] != null ? STEADY[i].dir() : m == Motion.THROW ? hand.dir().scale(0.65).add(v.normalize().scale(0.35)).normalize() : hand.dir();
        PowerInput.moved(p, side, a, SLOT[i], new Aim(hand.pos(), dir));
        VRClient.rumble(side, 0.12f, 0.9f);
    }

    /** A few sparks where it will go. */
    private static void mark(LocalPlayer p, Aim a, int color) {
        if (a == null || p.tickCount % 2 != 0) return;
        Vec3 to = p.level().clip(new ClipContext(a.pos(), a.pos().add(a.dir().scale(32)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        double t = p.tickCount * 0.4;
        var dust = new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), 0.9f);
        for (int k = 0; k < 2; k++) p.level().addParticle(dust, to.x + Math.cos(t + k * Math.PI) * 0.35, to.y + 0.1, to.z + Math.sin(t + k * Math.PI) * 0.35, 0, 0, 0);
    }
}
