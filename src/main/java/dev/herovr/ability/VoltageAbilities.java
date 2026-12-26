package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Speed and lightning. */
final class VoltageAbilities {
    private VoltageAbilities() {}

    static final int GLOW = 0xFFE94A;

    /** Everything around you slows to a crawl. */
    static final class Overclock extends Timed {
        Overclock() { super(HeroVR.id("overclock"), 120, 300); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            Fx.sound(p, on ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE, 0.9f, on ? 0.6f : 1.8f);
            Net.buzz(p, 2, 0.3f, on ? 0.8f : 0.3f);
        }

        @Override
        void during(ServerPlayer p) {
            for (Entity e : Shock.near(p, p.position(), 14)) {
                if (e instanceof LivingEntity l && p.tickCount % 5 == 0) {
                    l.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(12), 5, false, false), p);
                    l.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dev.herovr.gear.Upgrades.last(12), 1, false, false), p);
                } else if (e instanceof Projectile pr && pr.getOwner() != p && pr.getDeltaMovement().length() > 0.1) {
                    pr.setDeltaMovement(pr.getDeltaMovement().normalize().scale(0.1));
                    pr.hurtMarked = true;
                }
            }
            if (p.tickCount % 20 == 0) Fx.sound(p, SoundEvents.WARDEN_HEARTBEAT, 0.6f, 1.6f);
            if (p.tickCount % 3 == 0) Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 2, 0.4, 0.02);
        }
    }

    /** The running on water is in client/Moves. */
    static final class SuperSpeed extends Ability {
        SuperSpeed() { super(HeroVR.id("super_speed"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            buff(p, on);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.5f, on ? 1.8f : 1f);
        }

        private void buff(ServerPlayer p, boolean on) {
            Fx.modify(p, Attributes.MOVEMENT_SPEED, id, on ? 1.7 * dev.herovr.gear.Upgrades.speed(p, this) : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            Fx.modify(p, Attributes.STEP_HEIGHT, id, on ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
        }

        @Override
        public void onTick(ServerPlayer p) {
            buff(p, true);
            double fast = SetPowers.speed(p);
            if (fast < 0.3) return;
            PowerServer.cushion(p, 20);
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 0.5, 0), 3, 0.25, 0.05);
            if (!GearSet.VOLTAGE.worn(p)) return;
            // full set: you're a live wire
            for (LivingEntity e : Fx.living(p, p.position().add(0, 1, 0), 1.6)) {
                if (!PowerServer.ready(p, id.withSuffix("/" + e.getId()), 15)) continue;
                Shock.hurt(p, e, 5);
                Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.9).add(0, 0.4, 0));
                Fx.zigzag(p, p.position().add(0, 1, 0), e.getBoundingBox().getCenter(), GLOW);
                Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4f, 1.8f);
            }
        }
    }

    static final class Chain extends Ability {
        Chain() { super(HeroVR.id("chain_lightning"), Kind.TAP, 20); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 28, 0.6);
            int color = Fx.color(p, side, GLOW);
            Fx.zigzag(p, aim.pos(), hit.at(), color);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 1.6f);
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, hit.at(), 12, 0.2, 0.2);
            Set<Entity> done = new HashSet<>();
            LivingEntity now = hit.entity() instanceof LivingEntity e ? e : null;
            float damage = 7;
            while (now != null && damage > 2) {
                done.add(now);
                Vec3 at = now.getBoundingBox().getCenter();
                Shock.hurt(p, now, damage--);
                LivingEntity next = null;
                double best = 7;
                for (LivingEntity e : Fx.living(p, at, 7)) {
                    double d = e.getBoundingBox().getCenter().distanceTo(at);
                    if (d < best && !done.contains(e) && e.hasLineOfSight(now)) { best = d; next = e; }
                }
                if (next != null) Fx.zigzag(p, at, next.getBoundingBox().getCenter(), color);
                now = next;
            }
        }
    }

    /** The dash itself is in client/Moves. */
    static final class Dash extends Ability {
        Dash() { super(HeroVR.id("volt_dash"), Kind.TAP, 30); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 60);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 1.6f);
            int color = Fx.color(p, side, GLOW);
            Set<Entity> done = new HashSet<>();
            Vec3[] last = {p.position().add(0, 1, 0)};
            Later.repeat(p, 1, n -> {
                Vec3 at = p.position().add(0, 1, 0);
                if (at.distanceTo(last[0]) > 0.4) Fx.zigzag(p, last[0], at, color);
                last[0] = at;
                for (LivingEntity e : Fx.living(p, at, 1.8)) if (done.add(e)) { Shock.hurt(p, e, 6); Shock.shove(e, new Vec3(0, 0.45, 0)); }
                return n < 9;
            });
        }
    }
}
