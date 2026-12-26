package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Solid light. */
public final class PhotonAbilities {
    private PhotonAbilities() {}

    static final int GLOW = 0x9BE8FF;
    /** How long the blade is in a real hand. */
    public static final double BLADE = 1.25;

    /** A blade as long as you hold the button. In VR you swing it yourself; on a flat screen it slashes in front of you. */
    static final class Blade extends Ability {
        Blade() { super(HeroVR.id("photon_blade"), Kind.HOLD, 6); }

        @Override public boolean tracked() { return true; }
        @Override public void start(ServerPlayer p, Side side, Aim aim) { Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.7f, 2f); Net.buzz(p, side.ordinal(), 0.2f, 0.7f); }
        @Override public void release(ServerPlayer p, Side side, Aim aim, int ticks) { Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.5f, 2f); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim aim = PowerServer.aim(p, side);
            boolean real = VR.isVR(p);
            if (!real && ticks % 9 == 4) Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.7f);
            for (Entity e : Shock.near(p, aim.pos(), real ? 3 : 4)) {
                if (!(real ? touches(e, aim, e instanceof Projectile ? 0.5 : 0.12) : reaches(p, e, aim))) continue;
                if (e instanceof Projectile pr) {
                    if (pr.getOwner() == p) continue;
                    pr.setOwner(p);
                    pr.setDeltaMovement(p.getLookAngle().scale(Math.max(1, pr.getDeltaMovement().length())));
                    pr.hurtMarked = true;
                    spark(p, side, pr.position());
                } else if (e instanceof LivingEntity l && PowerServer.ready(p, id.withSuffix("/" + e.getId()), 9)) {
                    Shock.hurt(p, l, 7);
                    Shock.shove(l, ShieldBlock.flat(l.position().subtract(p.position())).scale(0.25).add(0, 0.1, 0));
                    spark(p, side, l.getBoundingBox().getCenter());
                }
            }
        }

        private static void spark(ServerPlayer p, Side side, Vec3 at) {
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at, 8, 0.15, 0.25);
            Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_HIT, 1f, 1.8f);
            Net.buzz(p, side.ordinal(), 0.12f, 0.9f);
        }

        private static boolean touches(Entity e, Aim aim, double wide) {
            var box = e.getBoundingBox().inflate(wide);
            return box.contains(aim.pos()) || box.clip(aim.pos(), aim.pos().add(aim.dir().scale(BLADE))).isPresent();
        }

        private static boolean reaches(ServerPlayer p, Entity e, Aim aim) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
            return to.length() < 3.3 + e.getBbWidth() / 2 && to.normalize().dot(aim.dir()) > 0.72 && (e instanceof Projectile || p.hasLineOfSight(e));
        }
    }

    /** A straight beam through everything in the way. */
    static final class Lance extends Ability {
        Lance() { super(HeroVR.id("photon_lance"), Kind.TAP, 30); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 to = p.level().clip(new ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(36 * dev.herovr.gear.Upgrades.range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            int color = Fx.color(p, side, GLOW);
            Net.beam(p, aim.pos(), to, 0xFF000000 | color, 0.09f, 9);
            for (LivingEntity e : Fx.living(p, aim.pos().lerp(to, 0.5), aim.pos().distanceTo(to) / 2 + 1))
                if (e.getBoundingBox().inflate(0.3).clip(aim.pos(), to).isPresent()) { Shock.hurt(p, e, 8); Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, e.getBoundingBox().getCenter(), 10, 0.2, 0.3); }
            Fx.puff(p, ParticleTypes.END_ROD, to, 10, 0.1, 0.1);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 1.8f);
            Net.buzz(p, side.ordinal(), 0.15f, 1f);
        }
    }
}
