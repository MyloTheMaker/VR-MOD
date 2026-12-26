package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class RepulsorAbilities {
    private RepulsorAbilities() {}

    static final int GLOW = 0xE07FE9FF;
    static final int FULL = 20;

    /** Hold to charge, let go to fire. The recoil that launches you is in client/Flight. */
    static final class Blast extends Ability {
        Blast() { super(HeroVR.id("repulsor_blast"), Kind.HOLD, 6); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks % 4 == 0 && ticks <= FULL)
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5f, 1.2f + 0.04f * ticks);
            Vec3 at = VR.aim(p, side).pos();
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, ticks >= FULL ? 3 : 1, 0.04, 0.04, 0.04, 0.01);
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            float charge = Math.min(1f, ticks / (float) FULL);
            Ray hit = Ray.cast(p, aim, 40, 0.25 + 0.25 * charge);
            // it may have thrown you (client/Flight), so land safely
            if (Recoil.launches(p.getLookAngle(), aim.dir()) || VR.isVR(p)) PowerServer.cushion(p, 140);
            var level = p.serverLevel();
            Net.beam(p, aim.pos(), hit.at(), 0xE0000000 | GearItem.glow(Loadout.of(p), GearSlot.wrist(side), GLOW), 0.04f + 0.1f * charge, 6);
            level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.25f + 0.35f * charge, 2f);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hit.at().x, hit.at().y, hit.at().z, 10 + (int) (20 * charge), 0.2, 0.2, 0.2, 0.3);
            if (hit.entity() != null) {
                hit.entity().hurt(level.damageSources().indirectMagic(p, p), (4 + 8 * charge) * dev.herovr.gear.Upgrades.power());
                PerkEffects.hit(p, hit.entity(), (4 + 8 * charge) * dev.herovr.gear.Upgrades.power());
                if (hit.entity() instanceof LivingEntity e) {
                    e.knockback(0.5 + 1.3 * charge, -aim.dir().x, -aim.dir().z);
                    e.hurtMarked = true;
                }
            }
        }
    }

    /** Flight: the push itself is in client/Flight; this does the sparks and keeps you from "falling". */
    static final class Thrust extends Ability {
        Thrust() { super(HeroVR.id("repulsor_thrust"), Kind.HOLD, 0); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            PowerServer.cushion(p, 80);
            Aim a = VR.aim(p, side);
            Vec3 out = VR.isVR(p) ? a.dir() : new Vec3(0, -1, 0);
            Vec3 at = VR.isVR(p) ? a.pos() : p.position().add(0, 0.7 * p.getScale(), 0);
            for (int i = 0; i < 2; i++)
                p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 0, out.x, out.y, out.z, 0.25 + 0.1 * i);
            if (ticks % 5 == 0) p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.12f, 1.7f);
        }
    }
}
