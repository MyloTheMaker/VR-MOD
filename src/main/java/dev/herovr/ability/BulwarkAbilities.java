package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Protecting people, and hitting the ground hard. */
final class BulwarkAbilities {
    private BulwarkAbilities() {}

    static final int GLOW = 0x8CF0A8;

    /** Tough and immovable, and every monster around comes for you instead of your friends. */
    static final class Fortify extends Timed {
        Fortify() { super(HeroVR.id("fortify"), 240, 360); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            Fx.modify(p, Attributes.KNOCKBACK_RESISTANCE, id, on ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
            if (!on) p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            Fx.sound(p, on ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.BEACON_DEACTIVATE, 1f, on ? 0.7f : 1.5f);
            if (on) { Fx.sound(p, SoundEvents.RAVAGER_ROAR, 0.5f, 1.5f); Net.buzz(p, 2, 0.4f, 1f); }
        }

        @Override
        void during(ServerPlayer p) {
            MobEffectInstance now = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
            if (now == null || now.getDuration() < 20) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, dev.herovr.gear.Upgrades.last(60), 1, true, false, false));
            if (p.tickCount % 10 == 0 && !p.isCreative()) for (LivingEntity e : Fx.living(p, p.position(), 16)) if (e instanceof Monster m && m.getTarget() != p) m.setTarget(p);
            var dust = Fx.dust(Fx.color(p, GearSlot.HEAD, GLOW), 0.9f);
            for (int i = 0; i < 2; i++) {
                double a = p.tickCount * 0.2 + i * Math.PI;
                Fx.puff(p, dust, p.position().add(Math.cos(a) * 0.9, 0.15, Math.sin(a) * 0.9), 1, 0, 0);
            }
        }
    }

    /** The jump is in client/Moves; this is the landing. */
    static final class Leap extends Ability {
        Leap() { super(HeroVR.id("rocket_leap"), Kind.TAP, 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 160);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.6f);
            Fx.puff(p, ParticleTypes.CAMPFIRE_COSY_SMOKE, p.position(), 10, 0.25, 0.02);
            Later.repeat(p, 1, n -> {
                if (n < 14) Fx.puff(p, ParticleTypes.FLAME, p.position().add(0, 0.7, 0), 4, 0.12, 0.03);
                if (n < 5) return true;
                if (p.isInWater() || p.isPassenger()) return false;
                if (!p.onGround()) return n < 160;
                if (!PowerServer.ready(p, PowerServer.LANDING, 10)) return false;
                slam(p, p.position(), 4.5, 7, 0.75);
                return false;
            });
        }
    }

    static void slam(ServerPlayer p, Vec3 at, double radius, float damage, double up) {
        Shock.ring(p, at, radius, damage, up);
        crumble(p, BlockPos.containing(at.x, at.y - 0.3, at.z), at, 50);
        Fx.sound(p, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.8f);
        Net.buzz(p, 2, 0.35f, 1f);
    }

    private static void crumble(ServerPlayer p, BlockPos ground, Vec3 at, int n) {
        var s = p.level().getBlockState(ground);
        if (!s.isAir()) p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.x, at.y + 0.2, at.z, n, 0.6, 0.15, 0.6, 0.25);
    }

    /** A wall of light in front of your hand (drawn by client/HeldLooks). */
    static final class Barrier extends Ability {
        Barrier() { super(HeroVR.id("barrier"), Kind.HOLD, 0); }

        @Override public boolean tracked() { return true; }
        @Override public void start(ServerPlayer p, Side side, Aim aim) { Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.9f); }
        @Override public void release(ServerPlayer p, Side side, Aim aim, int ticks) { Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.4f, 1.9f); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim aim = PowerServer.aim(p, side);
            Vec3 c = aim.pos().add(aim.dir().scale(1.6));
            for (Entity e : Shock.near(p, c, 3)) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(aim.pos());
                if (to.normalize().dot(aim.dir()) < 0.4) continue;
                if (e instanceof Projectile pr) {
                    Vec3 v = pr.getDeltaMovement();
                    if (pr.getOwner() == p || v.dot(aim.dir()) >= 0) continue;
                    // full set: straight back to whoever sent it
                    Entity by = GearSet.BULWARK.worn(p) ? pr.getOwner() : null;
                    Vec3 back = by != null ? by.getBoundingBox().getCenter().subtract(pr.position()).normalize() : aim.dir();
                    pr.setOwner(p);
                    pr.setDeltaMovement(back.scale(Math.max(by != null ? 1.4 : 0.5, v.length() * (by != null ? 1.1 : 0.4))));
                    pr.hurtMarked = true;
                    hit(p, side, pr.position());
                } else if (e instanceof LivingEntity l && to.length() < 2.4 + l.getBbWidth() / 2 && ticks % 2 == 0) {
                    Shock.shove(l, aim.dir().multiply(1, 0, 1).scale(0.35));
                }
            }
        }
    }

    private static void hit(ServerPlayer p, Side side, Vec3 at) {
        Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at, 8, 0.15, 0.15);
        Fx.sound(p, SoundEvents.SHIELD_BLOCK, 0.7f, 1.7f);
        Net.buzz(p, side.ordinal(), 0.15f, 0.9f);
    }

    /** Is a raised barrier between this player and whatever is hurting them? */
    static boolean stops(ServerPlayer p, DamageSource src) {
        Vec3 from = src.getSourcePosition();
        if (from == null || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)) return false;
        for (Side side : Side.values()) {
            if (!PowerServer.holding(p, side, Abilities.BARRIER)) continue;
            Vec3 to = from.subtract(p.position());
            if (ShieldBlock.flat(PowerServer.aim(p, side).dir()).dot(ShieldBlock.flat(to)) < 0.35) continue;
            hit(p, side, p.getEyePosition().add(ShieldBlock.flat(to)));
            return true;
        }
        return false;
    }

    /** A crack that runs away from you and throws up whatever it passes. */
    static final class Fissure extends Ability {
        Fissure() { super(HeroVR.id("fissure"), Kind.TAP, 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 way = ShieldBlock.flat(aim.dir());
            Set<Entity> done = new HashSet<>();
            Vec3[] at = {p.position().add(way)};
            Fx.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.6f);
            Net.buzz(p, 2, 0.3f, 1f);
            Later.repeat(p, 1, n -> {
                at[0] = at[0].add(way.scale(1.1));
                BlockPos b = BlockPos.containing(at[0]).above();
                int down = 0;
                while (down < 4 && p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty()) { b = b.below(); down++; }
                if (down == 0 || down == 4) return false; // a wall, or a hole
                at[0] = new Vec3(at[0].x, b.getY() + 1, at[0].z);
                crumble(p, b, at[0], 22);
                if (n % 2 == 0) Fx.sound(p, at[0], p.level().getBlockState(b).getSoundType().getBreakSound(), 1f, 0.6f);
                for (LivingEntity e : Fx.living(p, at[0].add(0, 0.6, 0), 1.4)) if (done.add(e)) { Shock.hurt(p, e, 8); Shock.shove(e, new Vec3(0, 0.85, 0)); }
                return n < 13;
            });
        }
    }
}
