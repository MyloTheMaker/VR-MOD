package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Jet Pack, Missile Rack, Helper Arms and Storm Cape. */
final class BackAbilities {
    private BackAbilities() {}

    /** Beside your back, to one side (-1 or 1). */
    static Vec3 shoulder(ServerPlayer p, double side, double up, double back) {
        double s = p.getScale();
        return p.position().add(Vec3.directionFromRotation(0, p.yBodyRot).scale(-back * s)).add(Vec3.directionFromRotation(0, p.yBodyRot + 90).scale(side * s)).add(0, up * s, 0);
    }

    static boolean foe(ServerPlayer p, LivingEntity e) { return e instanceof Enemy || e instanceof Mob m && m.getTarget() == p; }

    // ---------------------------------------------------------------- jet pack

    /** The flying is in client/Moves. */
    static final class Jet extends Ability {
        Jet() { super(HeroVR.id("jet_flight"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            PowerServer.cushion(p, 100);
            Fx.sound(p, on ? SoundEvents.FIREWORK_ROCKET_LAUNCH : SoundEvents.FIRE_EXTINGUISH, 0.6f, on ? 0.7f : 1.3f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.onGround() || p.isInWater()) return;
            PowerServer.cushion(p, 60);
            boolean hard = SetPowers.velocity(p).y > 0.05 || SetPowers.speed(p) > 0.5;
            boolean boots = Loadout.of(p).builtIn(dev.herovr.gear.GearSlot.BACK); // a mechanical suit has them in its boots
            for (int s = -1; s <= 1; s += 2) Fx.fly(p, hard ? ParticleTypes.FLAME : ParticleTypes.SMOKE, boots ? p.position().add(Vec3.directionFromRotation(0, p.getYRot() + 90).scale(s * 0.13 * p.getScale())) : shoulder(p, s * 0.27, 0.65, 0.35), new Vec3(0, hard ? -0.25 : -0.08, 0));
            if (hard && p.tickCount % 5 == 0) Fx.sound(p, SoundEvents.FIRECHARGE_USE, 0.2f, 0.5f);
        }
    }

    static final class Afterburner extends Ability {
        Afterburner() { super(HeroVR.id("afterburner"), Kind.TAP, 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 120);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.6f);
            Vec3 behind = p.position().add(0, 0.8, 0).subtract(p.getLookAngle().scale(1.2));
            for (LivingEntity e : Fx.living(p, behind, 2.2)) { Shock.hurt(p, e, 4); e.igniteForSeconds(4); }
            Later.repeat(p, 1, n -> {
                for (int s = -1; s <= 1; s += 2) Fx.puff(p, ParticleTypes.FLAME, shoulder(p, s * 0.27, 0.65, 0.4), 4, 0.08, 0.03);
                if (n % 2 == 0) Fx.puff(p, ParticleTypes.LARGE_SMOKE, shoulder(p, 0, 0.6, 0.5), 2, 0.1, 0.01);
                return n < 10;
            });
        }
    }

    // ---------------------------------------------------------------- missile rack

    static final class Swarm extends Ability {
        Swarm() { super(HeroVR.id("missile_swarm"), Kind.TAP, 140); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 48, 0.6).at();
            // whoever is nearest to where you point
            List<LivingEntity> foes = new ArrayList<>();
            for (LivingEntity e : Fx.living(p, p.position(), 40)) if (foe(p, e) && e.getBoundingBox().getCenter().subtract(aim.pos()).normalize().dot(aim.dir()) > 0.6) foes.add(e);
            foes.sort(Comparator.comparingDouble(e -> -e.getBoundingBox().getCenter().subtract(aim.pos()).normalize().dot(aim.dir())));
            Later.repeat(p, 2, n -> {
                Vec3 from = shoulder(p, n % 2 == 0 ? 0.35 : -0.35, 1.6, 0.2);
                Vec3 out = new Vec3(0, 1, 0).add(aim.dir().scale(0.5)).add(Vec3.directionFromRotation(0, p.yBodyRot + 90).scale((n % 2 == 0 ? 0.4 : -0.4) + p.getRandom().nextGaussian() * 0.15)).normalize();
                PowerShot.missile(p, from, out, foes.isEmpty() ? null : foes.get(n % foes.size()), at.add(Fx.jitter(p.getRandom(), foes.isEmpty() ? 1.2 : 0)));
                Fx.puff(p, ParticleTypes.SMOKE, from, 5, 0.08, 0.02);
                Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.7f, 1.2f + n * 0.05f);
                Net.buzz(p, 2, 0.05f, 0.5f);
                return n < (dev.herovr.gear.Upgrades.now() ? 11 : 7);
            });
        }
    }

    /** A little gun over your shoulder that looks after itself. */
    static final class Turret extends Ability {
        Turret() { super(HeroVR.id("auto_turret"), Kind.TOGGLE, 0); }

        @Override public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, on ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, 0.4f, 1.7f); }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.tickCount % 14 != 0) return;
            Vec3 from = shoulder(p, 0.35, 1.75, 0.1);
            LivingEntity best = null;
            double near = 18 * dev.herovr.gear.Upgrades.wide();
            for (LivingEntity e : Fx.living(p, from, 18)) if (foe(p, e) && e.distanceTo(p) < near && Shadowed.of(e) == null && p.hasLineOfSight(e)) { near = e.distanceTo(p); best = e; }
            if (best == null) return;
            Vec3 to = best.getBoundingBox().getCenter();
            Net.beam(p, from, to, 0xF0000000 | Fx.color(p, GearSlot.BACK, 0xFF5040), 0.025f, 4);
            Shock.hurt(p, best, 2.5f);
            Fx.puff(p, ParticleTypes.CRIT, to, 4, 0.1, 0.1);
            Fx.sound(p, SoundEvents.DISPENSER_LAUNCH, 0.35f, 1.9f);
        }
    }

    // ---------------------------------------------------------------- helper arms

    /** Four arms with a mind of their own: they hit what comes close, pluck shots out of the air and climb (client/Moves). Drawn by client/ArmLooks. */
    static final class Arms extends Ability {
        Arms() { super(HeroVR.id("helper_arms"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            Fx.sound(p, on ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, 0.8f, 0.8f);
            Fx.sound(p, on ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, 0.5f, 1.4f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            if (!p.onGround()) PowerServer.cushion(p, 40);
            for (Entity e : Shock.near(p, p.position().add(0, 1.2, 0), 3.4)) {
                if (!(e instanceof Projectile pr) || pr.getOwner() == p || pr.getDeltaMovement().length() < 0.2 || !PowerServer.ready(p, id.withSuffix("/catch"), 6)) continue;
                strike(p, pr.position());
                pr.discard();
                Fx.puff(p, ParticleTypes.CRIT, pr.position(), 6, 0.1, 0.1);
                Fx.sound(p, SoundEvents.SHIELD_BLOCK, 0.6f, 1.6f);
            }
            if (p.tickCount % 9 != 0) return;
            LivingEntity best = null;
            double near = 4.4 * dev.herovr.gear.Upgrades.wide();
            for (LivingEntity e : Fx.living(p, p.position().add(0, 1, 0), 4.4)) if (foe(p, e) && e.distanceTo(p) < near && Shadowed.of(e) == null) { near = e.distanceTo(p); best = e; }
            if (best == null) return;
            strike(p, best.getBoundingBox().getCenter());
            Shock.hurt(p, best, 5);
            Shock.shove(best, ShieldBlock.flat(best.position().subtract(p.position())).scale(0.55).add(0, 0.3, 0));
            Fx.sound(p, SoundEvents.IRON_GOLEM_ATTACK, 0.5f, 1.5f);
        }

        private static void strike(ServerPlayer p, Vec3 at) { strike(p, (p.tickCount / 3) % 4, at); }
        static void strike(ServerPlayer p, int arm, Vec3 at) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Strike(p.getId(), arm, at)); }
    }

    // ---------------------------------------------------------------- storm cape

    /** Your own way up is in client/Moves. */
    static final class Updraft extends Ability {
        Updraft() { super(HeroVR.id("updraft"), Kind.TAP, 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 160);
            Vec3 at = p.position();
            for (Entity e : Shock.near(p, at, 5)) { if (e instanceof LivingEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) Shock.shove(e, ShieldBlock.flat(e.position().subtract(at)).scale(0.3).add(0, 1.15, 0)); }
            Later.repeat(p, 1, n -> { // a whirl going up
                for (int i = 0; i < 6; i++) {
                    double a = n * 0.7 + i * Math.PI / 3, r = 0.8 + n * 0.12;
                    Fx.fly(p, ParticleTypes.CLOUD, at.add(Math.cos(a) * r, n * 0.35, Math.sin(a) * r), new Vec3(-Math.sin(a) * 0.15, 0.3, Math.cos(a) * 0.15));
                }
                return n < 12;
            });
            Fx.sound(p, SoundEvents.PHANTOM_FLAP, 1f, 0.6f);
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
        }
    }

    /** A thundercloud where you point. It goes for enemies first. */
    static final class Tempest extends Ability {
        Tempest() { super(HeroVR.id("tempest"), Kind.TAP, 300); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 there = Ray.cast(p, aim, 40, 0.6).at();
            // a storm in the air comes down on the ground below
            Vec3 at = p.level().clip(new net.minecraft.world.level.ClipContext(there.add(0, 0.5, 0), there.add(0, -40, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, p)).getLocation();
            Fx.sound(p, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 2f, 0.6f);
            Later.repeat(p, 1, n -> {
                if (n < 85) for (int i = 0; i < 8; i++) Fx.far(p, i == 0 ? ParticleTypes.CLOUD : ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(p.getRandom().nextGaussian() * 2.6, 8 + p.getRandom().nextGaussian() * 0.5, p.getRandom().nextGaussian() * 2.6), 1, 0.3, 0);
                for (int i = 0; i < 6; i++) Fx.fly(p, ParticleTypes.FALLING_WATER, at.add(p.getRandom().nextGaussian() * 3, 8.5, p.getRandom().nextGaussian() * 3), Vec3.ZERO);
                if (n % 9 == 8) {
                    List<LivingEntity> foes = Fx.living(p, at, 8);
                    foes.removeIf(e -> !foe(p, e));
                    bolt(p, foes.isEmpty() ? at.add(p.getRandom().nextGaussian() * 3, 0, p.getRandom().nextGaussian() * 3) : foes.get(p.getRandom().nextInt(foes.size())).position());
                }
                return n < 100;
            });
        }

        private static void bolt(ServerPlayer p, Vec3 at) {
            var b = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
            if (b == null) return;
            b.moveTo(at);
            b.setVisualOnly(true); // no fires, no charged creepers
            p.serverLevel().addFreshEntity(b);
            for (LivingEntity e : Fx.living(p, at, 2.2)) Shock.hurt(p, e, 7);
        }
    }
}
