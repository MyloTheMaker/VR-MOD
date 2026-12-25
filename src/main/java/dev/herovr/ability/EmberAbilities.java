package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Fire. None of it burns blocks. */
final class EmberAbilities {
    private EmberAbilities() {}

    /** Full set: hotter. */
    private static float heat(ServerPlayer p) { return GearSet.EMBER.worn(p) ? 1.5f : 1f; }

    static void burn(ServerPlayer p, LivingEntity e, float damage, int seconds) {
        Shock.hurt(p, e, damage * heat(p));
        e.igniteForSeconds(seconds * heat(p));
    }

    static final class Aura extends Timed {
        Aura() { super(HeroVR.id("flame_aura"), 240, 240); }

        @Override
        void changed(ServerPlayer p, boolean on) { Fx.sound(p, on ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, 0.8f, on ? 0.8f : 1.2f); }

        @Override
        void during(ServerPlayer p) {
            for (int i = 0; i < 3; i++) {
                double a = p.tickCount * 0.35 + i * Math.PI * 2 / 3, y = (p.tickCount * 0.06 + i * 0.33) % 1 * p.getBbHeight(), r = 0.9 * p.getScale();
                Fx.fly(p, ParticleTypes.FLAME, p.position().add(Math.cos(a) * r, y, Math.sin(a) * r), new Vec3(0, 0.03, 0));
            }
            if (p.tickCount % 10 == 0) for (LivingEntity e : Fx.living(p, p.position().add(0, 1, 0), 2.6)) burn(p, e, 2, 3);
        }
    }

    /** The gliding is in client/Moves. */
    static final class Glide extends Ability {
        Glide() { super(HeroVR.id("blaze_glide"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            PowerServer.cushion(p, 100);
            Fx.sound(p, on ? SoundEvents.BLAZE_SHOOT : SoundEvents.PHANTOM_FLAP, 0.5f, 1.3f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.onGround() || p.isInWater()) return;
            PowerServer.cushion(p, 60);
            Vec3 back = Vec3.directionFromRotation(0, p.yBodyRot).scale(-0.35), side = Vec3.directionFromRotation(0, p.yBodyRot + 90);
            for (int s = -1; s <= 1; s += 2) Fx.fly(p, p.tickCount % 3 == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, p.position().add(back).add(side.scale(s * (0.5 + p.getRandom().nextDouble() * 0.7))).add(0, 1.2, 0), new Vec3(0, -0.02, 0));
        }
    }

    static final class Stream extends Ability {
        Stream() { super(HeroVR.id("flame_stream"), Kind.HOLD, 4); }

        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim aim = PowerServer.aim(p, side);
            Vec3 from = Fx.nozzle(p, aim);
            for (int i = 0; i < 5; i++)
                Fx.fly(p, heat(p) > 1 && i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, from, aim.dir().add(Fx.jitter(p.getRandom(), 0.09)).scale(0.45 + p.getRandom().nextDouble() * 0.35));
            if (ticks % 4 == 0) { Fx.sound(p, SoundEvents.FIRECHARGE_USE, 0.25f, 0.7f); Net.buzz(p, side.ordinal(), 0.1f, 0.4f); }
            if (ticks % 5 != 0) return;
            for (LivingEntity e : Fx.living(p, aim.pos(), 8.5)) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(aim.pos());
                if (to.length() > 1.6 && to.normalize().dot(aim.dir()) < 0.86 || !p.hasLineOfSight(e)) continue;
                burn(p, e, 3, 4);
            }
        }
    }

    static final class Nova extends Ability {
        Nova() { super(HeroVR.id("flame_nova"), Kind.TAP, 100); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = p.position();
            for (LivingEntity e : Fx.living(p, at, 6)) {
                burn(p, e, 8, 6);
                Shock.shove(e, ShieldBlock.flat(e.position().subtract(at)).scale(0.8).add(0, 0.45, 0));
            }
            for (int ring = 0; ring < 3; ring++) for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20;
                Fx.fly(p, ParticleTypes.FLAME, at.add(Math.cos(a) * 0.7, 0.3 + ring * 0.6, Math.sin(a) * 0.7), new Vec3(Math.cos(a), 0.04 * ring, Math.sin(a)).scale(0.42 - 0.07 * ring));
            }
            Fx.puff(p, ParticleTypes.LAVA, at.add(0, 0.5, 0), 16, 0.6, 0);
            Fx.sound(p, SoundEvents.BLAZE_SHOOT, 1f, 0.6f);
            Fx.sound(p, SoundEvents.MACE_SMASH_GROUND, 0.7f, 0.8f);
            Net.buzz(p, 2, 0.35f, 1f);
        }
    }
}
