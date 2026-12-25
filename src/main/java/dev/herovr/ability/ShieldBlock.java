package dev.herovr.ability;

import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/**
 * Blocking with the arm shield. In VR: raise that arm towards the attacker. Without tracked hands: hold the throw
 * button and face them.
 */
public final class ShieldBlock {
    private ShieldBlock() {}

    public static boolean blocks(ServerPlayer p, DamageSource src) {
        Loadout l = Loadout.of(p);
        Side side = l.shieldSide();
        Vec3 from = src.getSourcePosition();
        if (side == null || from == null || !l.powers() || l.isOn(Abilities.SHIELD_THROW) || src.is(DamageTypeTags.BYPASSES_SHIELD)) return false;
        Vec3 to = flat(from.subtract(p.position()));
        Aim hand = VR.hand(p, side);
        boolean up = hand != null && raised(p.position(), p.getScale(), hand.pos(), to);
        boolean ready = PowerServer.holding(p, side, Abilities.SHIELD_THROW) && flat(p.getLookAngle()).dot(to) > 0.2;
        if (!up && !ready) return false;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1f, 1.2f);
        dev.herovr.gear.Awards.give(p, "block");
        Net.buzz(p, side.ordinal(), 0.2f, 1f);
        if (src.getDirectEntity() instanceof net.minecraft.world.entity.LivingEntity e && e == src.getEntity()) e.knockback(0.6, to.x * -1, to.z * -1);
        return true;
    }

    /** Chest height or higher, and held out on the attacker's side. */
    static boolean raised(Vec3 feet, float scale, Vec3 hand, Vec3 to) {
        Vec3 off = hand.subtract(feet).scale(1 / scale);
        return off.y > 0.95 && new Vec3(off.x, 0, off.z).length() > 0.12 && flat(off).dot(to) > 0.45;
    }

    static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
    }
}
