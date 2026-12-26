package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Water. */
public final class RiptideAbilities {
    private RiptideAbilities() {}

    static final int GLOW = 0x5CE0F0;
    /** How far the water jet reaches (the client draws it). */
    public static double reach(net.minecraft.world.entity.player.Player p) { return GearSet.RIPTIDE.worn(p) ? 18 : 12; }

    /** Everything alive nearby shows through walls for a while. */
    static final class Sonar extends Ability {
        Sonar() { super(HeroVR.id("sonar"), Kind.TAP, 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            int n = 0;
            for (LivingEntity e : Fx.living(p, p.position(), 40)) { e.addEffect(new MobEffectInstance(MobEffects.GLOWING, dev.herovr.gear.Upgrades.last(140), 0, false, false), p); n++; }
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.herovr.sonar", n), true);
            var dust = Fx.dust(Fx.color(p, GearSlot.HEAD, GLOW), 1.1f);
            Later.repeat(p, 2, r -> {
                for (int i = 0; i < 28; i++) {
                    double a = i * Math.PI / 14, d = 1.5 + r * 1.5;
                    Fx.puff(p, dust, p.position().add(Math.cos(a) * d, 0.4, Math.sin(a) * d), 1, 0, 0);
                }
                return r < 7;
            });
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.7f);
            Fx.sound(p, SoundEvents.CONDUIT_ACTIVATE, 0.7f, 1.5f);
        }
    }

    /** The swimming is in client/Moves. */
    static final class Torrent extends Ability {
        Torrent() { super(HeroVR.id("torrent"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.5f, on ? 1.4f : 0.9f); }

        @Override
        public void onTick(ServerPlayer p) {
            if (!p.isInWater()) return;
            PowerServer.cushion(p, 60); // leaping out
            if (SetPowers.speed(p) > 0.3) Fx.puff(p, ParticleTypes.BUBBLE, p.position().add(0, 0.6, 0), 6, 0.3, 0.05);
        }
    }

    /** Client/Moves pushes you back, and client/HeldLooks draws it. */
    static final class Jet extends Ability {
        Jet() { super(HeroVR.id("water_jet"), Kind.HOLD, 0); }

        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            PowerServer.cushion(p, 50);
            Aim aim = PowerServer.aim(p, side);
            Ray hit = Ray.cast(p, aim, reach(p), 0.45);
            boolean strong = GearSet.RIPTIDE.worn(p);
            Fx.puff(p, ParticleTypes.SPLASH, hit.at(), 5, 0.25, 0.1);
            if (ticks % 3 == 0) Fx.puff(p, ParticleTypes.CLOUD, hit.at(), 1, 0.15, 0.02);
            if (ticks % 6 == 0) { Fx.sound(p, SoundEvents.PLAYER_SWIM, 0.4f, 1.3f); Net.buzz(p, side.ordinal(), 0.12f, 0.35f); }
            p.clearFire();
            if (hit.entity() instanceof LivingEntity e) {
                e.clearFire();
                Vec3 v = e.getDeltaMovement().add(aim.dir().multiply(1, 0.5, 1).scale(strong ? 0.3 : 0.18));
                e.setDeltaMovement(v.length() > 1.3 ? v.normalize().scale(1.3) : v);
                e.hurtMarked = true;
                if (ticks % 10 == 0) Shock.hurt(p, e, (e.isSensitiveToWater() || e.fireImmune() ? 5 : 1.5f) * (strong ? 1.6f : 1));
            } else douse(p, hit.at());
        }
    }

    /** Puts out fires around a point. */
    static void douse(ServerPlayer p, Vec3 at) {
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-1, -1, -1), BlockPos.containing(at).offset(1, 1, 1)))
            if (p.level().getBlockState(b).getBlock() instanceof BaseFireBlock && p.level().mayInteract(p, b)) {
                p.level().removeBlock(b, false);
                Fx.sound(p, at, SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.4f);
            }
    }

    static final class Wave extends Ability {
        Wave() { super(HeroVR.id("tidal_wave"), Kind.TAP, 90); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 way = ShieldBlock.flat(aim.dir()), across = new Vec3(-way.z, 0, way.x), from = p.position();
            Set<Entity> done = new HashSet<>();
            float damage = GearSet.RIPTIDE.worn(p) ? 9 : 6;
            Fx.sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.6f);
            Net.buzz(p, 2, 0.35f, 0.9f);
            Later.repeat(p, 1, n -> {
                Vec3 at = from.add(way.scale(1.5 + n * 0.9));
                double high = 2.2 * Math.sin(Math.PI * (n + 3) / 18.0);
                for (double x = -3; x <= 3; x += 0.5) {
                    Vec3 b = at.add(across.scale(x));
                    double top = high * (1 - x * x / 14);
                    for (double y = 0.1; y < top; y += 0.45) Fx.fly(p, ParticleTypes.SPLASH, b.add(0, y, 0), way.scale(0.2));
                    Fx.fly(p, ParticleTypes.CLOUD, b.add(0, top, 0), way.scale(0.25));
                }
                for (LivingEntity e : Fx.living(p, at.add(0, 1, 0), 3)) {
                    if (Math.abs(e.position().subtract(at).dot(way)) > 1.6) continue;
                    Vec3 v = way.scale(0.85);
                    e.setDeltaMovement(v.x, Math.max(e.getDeltaMovement().y, 0.28), v.z);
                    e.hurtMarked = true;
                    e.clearFire();
                    if (done.add(e)) Shock.hurt(p, e, damage);
                }
                douse(p, at);
                if (n % 4 == 0) Fx.sound(p, at, SoundEvents.PLAYER_SPLASH, 0.6f, 0.7f);
                return n < 13;
            });
        }
    }
}
