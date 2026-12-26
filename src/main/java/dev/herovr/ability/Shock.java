package dev.herovr.ability;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Shockwaves: things that shove everyone around or in front of you. */
public final class Shock {
    private Shock() {}

    public static List<Entity> near(ServerPlayer p, Vec3 at, double radius) {
        return p.level().getEntities(p, new AABB(at, at).inflate(radius), e -> e.isAlive() && !e.isSpectator()
            && !(e instanceof Player o && !p.canHarmPlayer(o)) && !Infected.allied(e, p) && e.getBoundingBox().getCenter().distanceTo(at) <= radius + 1);
    }

    /** A ring on the ground: hurts and throws up. */
    public static void ring(ServerPlayer p, Vec3 at, double size, float damage, double up) {
        double radius = size * dev.herovr.gear.Upgrades.wide();
        for (Entity e : near(p, at, radius)) {
            if (!(e instanceof LivingEntity)) continue;
            double fall = 1 - Math.min(0.7, e.position().distanceTo(at) / radius * 0.7);
            Vec3 out = ShieldBlock.flat(e.position().subtract(at));
            hurt(p, e, (float) (damage * fall));
            shove(e, out.scale(0.5 * fall).add(0, up * fall, 0));
        }
        int n = (int) (radius * 10);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            p.serverLevel().sendParticles(ParticleTypes.CLOUD, at.x + Math.cos(a) * 0.6, at.y + 0.15, at.z + Math.sin(a) * 0.6, 0, Math.cos(a), 0.05, Math.sin(a), radius * 0.09);
        }
    }

    /** A wave in front of you: hurts, shoves away and turns arrows round. */
    public static void cone(ServerPlayer p, Vec3 from, Vec3 dir, double reach, float damage, double push) {
        double range = reach * dev.herovr.gear.Upgrades.range();
        for (Entity e : near(p, from, range)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(from);
            if (to.length() > 1.5 && to.normalize().dot(dir) < 0.55) continue;
            double fall = 1 - Math.min(0.6, to.length() / range * 0.6);
            if (e instanceof Projectile) { shove(e, dir.scale(push * 1.5)); continue; }
            if (e instanceof LivingEntity && damage > 0) hurt(p, e, (float) (damage * fall));
            shove(e, dir.scale(push * fall).add(0, 0.25 * fall, 0));
        }
        for (int i = 0; i < 24; i++) {
            Vec3 r = new Vec3(p.getRandom().nextGaussian(), p.getRandom().nextGaussian(), p.getRandom().nextGaussian()).scale(0.22);
            Vec3 d = dir.add(r);
            p.serverLevel().sendParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 0, d.x, d.y, d.z, range * 0.09);
        }
    }

    /** Vivecraft's own hand hits may land in the same moment, so don't let their hurt time swallow this one. */
    public static void hurt(ServerPlayer p, Entity e, float damage) {
        e.invulnerableTime = 0;
        float all = damage * dev.herovr.gear.Upgrades.power();
        e.hurt(p.damageSources().playerAttack(p), all);
        PerkEffects.hit(p, e, all);
    }

    public static void shove(Entity e, Vec3 v) {
        double resist = e instanceof LivingEntity l ? 1 - l.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) : 1;
        e.setDeltaMovement(e.getDeltaMovement().scale(0.3).add(v.scale(Math.max(0, resist))));
        e.hurtMarked = true;
        e.hasImpulse = true;
    }
}
