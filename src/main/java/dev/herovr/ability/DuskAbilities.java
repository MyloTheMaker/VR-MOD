package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.magic.Spells;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Shadows. Hitting from behind (the full set) is in SetPowers. */
public final class DuskAbilities {
    private DuskAbilities() {}

    static final int GLOW = 0xB48CFF;

    static void lose(ServerPlayer p, Mob m) {
        if (m.getTarget() != p) return;
        m.setTarget(null);
        m.getNavigation().stop();
    }

    /** Invisible until time's up or you attack. Mobs can't pick you while it lasts (SetPowers.target). */
    static final class Vanish extends Timed {
        Vanish() { super(HeroVR.id("vanish"), 240, 300); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            if (!on) p.removeEffect(MobEffects.INVISIBILITY);
            Fx.puff(p, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1, 0), 24, 0.35, 0.03);
            Fx.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7f, on ? 1.3f : 0.9f);
        }

        @Override
        void during(ServerPlayer p) {
            MobEffectInstance now = p.getEffect(MobEffects.INVISIBILITY);
            if (now == null || now.getDuration() < 20) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, dev.herovr.gear.Upgrades.last(60), 0, true, false, false));
            if (p.tickCount % 5 == 0) for (LivingEntity e : Fx.living(p, p.position(), 32)) if (e instanceof Mob m) lose(p, m);
        }
    }

    /** Where there's room to stand at someone's back, or null. */
    @javax.annotation.Nullable
    public static Vec3 behind(ServerPlayer p, LivingEntity e) {
        Vec3 back = ShieldBlock.flat(e.getLookAngle()).scale(-(0.9 + e.getBbWidth() / 2));
        for (double up = 0; up <= 1; up += 0.5) {
            Vec3 to = e.position().add(back).add(0, up, 0);
            if (p.level().noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) return to;
        }
        return null;
    }

    /** Behind whoever you point at, or just over there. */
    static final class Step extends Ability {
        Step() { super(HeroVR.id("shadow_step"), Kind.TAP, 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 24, 0.7);
            Vec3 to = hit.entity() instanceof LivingEntity e ? behind(p, e) : null;
            if (to != null) {
                Vec3 d = hit.entity().position().subtract(to); // facing their back
                smoke(p);
                PowerServer.cushion(p, 60);
                boolean vr = VR.isVR(p); // there your head turns itself
                p.teleportTo(p.serverLevel(), to.x, to.y, to.z, vr ? p.getYRot() : (float) Math.toDegrees(Math.atan2(-d.x, d.z)), vr ? p.getXRot() : 0);
                smoke(p);
                return;
            }
            smoke(p);
            if (!Spells.blink(p, aim, 18)) Fx.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.5f); else smoke(p);
        }

        private static void smoke(ServerPlayer p) {
            Vec3 at = p.position().add(0, 1, 0);
            Fx.puff(p, ParticleTypes.SMOKE, at, 20, 0.3, 0.02);
            Fx.puff(p, Fx.dust(Fx.color(p, GearSlot.BACK, GLOW), 1.2f), at, 12, 0.35, 0);
            Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.5f);
        }
    }

    static final class Disc extends Ability {
        Disc() { super(HeroVR.id("moon_disc"), Kind.TAP, 10); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerShot.fire(p, PowerShot.Kind.DISC, ModContent.MOON_DISC.toStack(), aim.pos(), aim.dir(), 2.1f);
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.6f);
        }
    }

    static final class Smoke extends Ability {
        Smoke() { super(HeroVR.id("smoke_bomb"), Kind.TAP, 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 14, 0.3).at().add(0, 0.6, 0);
            Fx.sound(p, at, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 0.6f);
            Later.repeat(p, 2, n -> {
                for (int i = 0; i < 7; i++) Fx.fly(p, ParticleTypes.LARGE_SMOKE, at.add(Fx.jitter(p.getRandom(), 1.3)), new Vec3(0, 0.02, 0));
                if (n % 2 == 0) Fx.fly(p, ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(Fx.jitter(p.getRandom(), 1.2)), new Vec3(0, 0.01, 0));
                if (n % 5 == 0) {
                    for (LivingEntity e : Fx.living(p, at, 3.8)) {
                        e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, dev.herovr.gear.Upgrades.last(40), 0), p);
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(30), 2), p);
                        if (e instanceof Mob m) lose(p, m);
                    }
                    if (p.position().distanceTo(at) < 3.8) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, dev.herovr.gear.Upgrades.last(25), 0, true, false, false));
                }
                return n < 50;
            });
        }
    }
}
