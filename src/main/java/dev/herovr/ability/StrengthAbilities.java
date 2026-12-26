package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Strength bracers. In VR just do it: punch, slam the ground, clap (client/Gestures notices). On a flat screen they're
 * on the button: punch, or slam when you look at the floor.
 */
public final class StrengthAbilities {
    private StrengthAbilities() {}

    static final class Punch extends Ability {
        Punch() { super(HeroVR.id("power_punch"), Kind.TAP, 8); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (aim.dir().y < -0.75 && p.onGround()) slam(p, p.position(), 0.8f);
            else punch(p, side, aim, 0.8f);
        }
    }

    static final class Clap extends Ability {
        Clap() { super(HeroVR.id("thunderclap"), Kind.TAP, 20); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) { clap(p, aim, 0.8f); }
    }

    /** From the network: a real movement. */
    public static void gesture(ServerPlayer p, int kind, Side side, Vec3 pos, Vec3 dir, float strength) {
        Ability a = kind == 2 ? Abilities.THUNDERCLAP : kind < 2 ? Abilities.POWER_PUNCH : Hammer.side(p) != null ? Abilities.HAMMER_THROW : Abilities.AXE_THROW;
        dev.herovr.gear.Upgrades.run(dev.herovr.gear.Upgrades.boost(p, a, side), () -> made(p, kind, side, pos, dir, strength));
    }

    private static void made(ServerPlayer p, int kind, Side side, Vec3 pos, Vec3 dir, float strength) {
        Loadout l = Loadout.of(p);
        if (!p.isAlive() || p.isSpectator()) return;
        if (kind == 3) { // a core pushed into a device: the one in your other hand
            if (!PowerServer.ready(p, HeroVR.id("socket"), 10)) return;
            dev.herovr.gear.GearSlot slot = strength > 0.5f ? dev.herovr.gear.GearSlot.HEAD : dev.herovr.gear.GearSlot.wrist(side);
            for (var h : net.minecraft.world.InteractionHand.values()) if (dev.herovr.cosmic.CoreItem.set(p, p.getItemInHand(h), slot)) return;
            return;
        }
        if (kind >= 6 || kind >= 4 && Hammer.side(p) != null) { Hammer.gesture(p, kind, side, PowerServer.checkedAim(p, pos, dir), strength); return; }
        if (kind == 4 || kind == 5) { // the axe: swung, or called
            if (!l.powers() || !l.wears(dev.herovr.gear.ModContent.STORM_AXE.get()) || !Float.isFinite(strength)) return;
            Aim a = PowerServer.checkedAim(p, pos, dir);
            AxeAbilities.HANDS.add(p.getUUID());
            if (kind == 4) AxeAbilities.swing(p, a.pos(), a.dir(), Math.clamp(strength, 0f, 1f), true);
            else if (l.isOn(Abilities.AXE_THROW) && PowerServer.ready(p, HeroVR.id("axe_call"), 10)) AxeAbilities.recall(p);
            return;
        }
        if (!l.powers() || !l.provides(Abilities.POWER_PUNCH, side)) return;
        if (!Float.isFinite(strength) || !PowerServer.ready(p, HeroVR.id("gesture_" + (kind & 3) + "/" + side.ordinal()), kind == 0 ? 7 : 16)) return;
        float s = Math.clamp(strength, 0f, 1f);
        Aim aim = PowerServer.checkedAim(p, pos, dir);
        switch (kind) {
            case 0 -> punch(p, side, aim, s);
            case 1 -> slam(p, new Vec3(aim.pos().x, p.getY(), aim.pos().z), s);
            case 2 -> clap(p, aim, s);
            default -> {}
        }
    }

    private static void punch(ServerPlayer p, Side side, Aim aim, float s) {
        Aim from = new Aim(aim.pos().subtract(aim.dir().scale(0.4)), aim.dir());
        Ray hit = Ray.cast(p, from, 2.6 * Math.max(1, p.getScale()), 0.35);
        if (!(hit.entity() instanceof LivingEntity e)) return;
        Shock.hurt(p, e, 4 + 8 * s);
        dev.herovr.gear.Awards.give(p, "punch");
        Shock.shove(e, aim.dir().multiply(1, 0.4, 1).normalize().scale(0.7 + 1.9 * s).add(0, 0.3 + 0.2 * s, 0));
        Vec3 at = e.getBoundingBox().getCenter();
        p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        p.serverLevel().playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.7f);
        Net.buzz(p, side.ordinal(), 0.15f, 1f);
    }

    private static void slam(ServerPlayer p, Vec3 at, float s) {
        Shock.ring(p, at, 3 + 3 * s, 3 + 5 * s, 0.5 + 0.5 * s);
        var ground = p.level().getBlockState(p.blockPosition().below());
        if (!ground.isAir()) p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, 60, 1.2, 0.1, 1.2, 0.3);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1f, 0.9f);
        Net.buzz(p, 2, 0.3f, 1f);
    }

    private static void clap(ServerPlayer p, Aim aim, float s) {
        Shock.cone(p, aim.pos(), aim.dir(), 6 + 5 * s, 2 + 3 * s, 1.2 + 1.4 * s);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8f, 1.3f);
        Net.buzz(p, 2, 0.3f, 1f);
    }
}
