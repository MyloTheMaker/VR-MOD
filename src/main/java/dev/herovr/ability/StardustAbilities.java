package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Stars and gravity. The full set recharges everything faster (Ability.wait). */
final class StardustAbilities {
    private StardustAbilities() {}

    static final int GLOW = 0xBFD4FF;

    static final class Starfall extends Ability {
        Starfall() { super(HeroVR.id("starfall"), Kind.TAP, 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 40, 0.8).at();
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 0.8f);
            var dust = Fx.dust(Fx.color(p, GearSlot.HEAD, GLOW), 1.3f);
            Later.repeat(p, 3, n -> {
                Vec3 to = at.add(p.getRandom().nextGaussian() * 1.8, 0, p.getRandom().nextGaussian() * 1.8);
                // from the sky, or from the ceiling
                Vec3 up = to.add(p.getRandom().nextGaussian() * 2, 15, p.getRandom().nextGaussian() * 2);
                Vec3 from = p.level().clip(new ClipContext(to.add(0, 0.5, 0), up, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().lerp(to, 0.05);
                PowerShot.fire(p, PowerShot.Kind.FALLING, Items.NETHER_STAR.getDefaultInstance(), from, to.subtract(from).normalize(), 1.1f);
                Fx.puff(p, dust, at.add(0, 0.2, 0), 6, 1.2, 0);
                return n < 11;
            });
        }
    }

    /** The flying is in client/Moves. */
    static final class Comet extends Ability {
        Comet() { super(HeroVR.id("comet_flight"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            PowerServer.cushion(p, 100);
            Fx.sound(p, on ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1.4f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.onGround()) return;
            PowerServer.cushion(p, 60);
            boolean fast = SetPowers.speed(p) > 0.6;
            if (fast || p.tickCount % 6 == 0) Fx.puff(p, ParticleTypes.END_ROD, p.position().add(0, 0.5, 0), 1, 0.15, 0.01);
            if (fast) Fx.puff(p, Fx.dust(Fx.color(p, GearSlot.BACK, GLOW), 1.2f), p.position().add(0, 0.5, 0), 3, 0.2, 0);
        }
    }

    static final class StarShot extends Ability {
        StarShot() { super(HeroVR.id("star_shot"), Kind.TAP, 10); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerShot.fire(p, PowerShot.Kind.STAR, Items.NETHER_STAR.getDefaultInstance(), aim.pos(), aim.dir(), 1.3f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.5f);
        }
    }

    static final class Well extends Ability {
        Well() { super(HeroVR.id("gravity_well"), Kind.TAP, 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 24, 0.5).at().subtract(aim.dir().scale(0.5)).add(0, 1, 0);
            int color = Fx.color(p, side, GLOW);
            Fx.sound(p, at, SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
            Later.repeat(p, 1, n -> {
                for (int i = 0; i < 6; i++) { // falling in
                    double a = p.getRandom().nextDouble() * Math.PI * 2, r = 1.5 + p.getRandom().nextDouble() * 2.5;
                    Vec3 off = new Vec3(Math.cos(a) * r, p.getRandom().nextGaussian() * 0.6, Math.sin(a) * r);
                    Fx.fly(p, i < 4 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD, at.add(off), off.scale(-0.08).add(-Math.sin(a) * 0.1, 0, Math.cos(a) * 0.1));
                }
                Fx.puff(p, Fx.dust(color, 1.8f), at, 3, 0.12, 0);
                if (n >= 70) {
                    for (LivingEntity e : Fx.living(p, at, 4)) { Shock.hurt(p, e, 9); Shock.shove(e, e.getBoundingBox().getCenter().subtract(at).normalize().scale(1.1).add(0, 0.3, 0)); }
                    Fx.puff(p, ParticleTypes.END_ROD, at, 50, 0.2, 0.3);
                    Fx.sound(p, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.7f);
                    Net.buzz(p, 2, 0.3f, 0.7f);
                    return false;
                }
                for (Entity e : Shock.near(p, at, 9)) {
                    Vec3 to = at.subtract(e.getBoundingBox().getCenter());
                    double hold = e instanceof LivingEntity l ? 1 - l.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 1;
                    if (to.length() < 0.2 || hold <= 0) continue;
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.8).add(to.normalize().scale(0.16 * hold)).add(0, 0.05 * hold, 0));
                    e.hurtMarked = true;
                }
                if (n % 14 == 0) Fx.sound(p, at, SoundEvents.BEACON_AMBIENT, 1f, 0.5f + n * 0.01f);
                return true;
            });
        }
    }
}
