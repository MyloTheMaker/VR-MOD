package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.Awards;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Darkness. What being a shadow means is in Shadowed, how it looks in client/ShadowLooks. */
public final class UmbralAbilities {
    private UmbralAbilities() {}

    static final double RANGE = 26;
    private static final int LASTS = 20 * 45, PLAYER_LASTS = 20 * 5, MOST = 12;
    /** Too big to swallow. */
    private static final float BOSS = 100;

    /** Hold out your hand and sweep it over them: one after the other they turn into shadows. */
    static final class Engulf extends Ability {
        Engulf() { super(HeroVR.id("engulf"), Kind.HOLD, 10); }

        @Override public boolean tracked() { return true; }

        @Override public void start(ServerPlayer p, Side side, Aim aim) { Fx.sound(p, SoundEvents.WARDEN_AMBIENT, 0.6f, 0.6f); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim aim = PowerServer.aim(p, side);
            // darkness creeping out over the ground
            if (ticks % 2 == 0) {
                double d = 1.5 + (ticks % 30) * 0.6;
                Vec3 at = p.position().add(ShieldBlock.flat(aim.dir()).scale(d));
                p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.05, at.z, 3, 0.5, 0.02, 0.5, 0.005);
            }
            if (ticks % 20 == 0) Net.buzz(p, side.ordinal(), 0.2f, 0.3f);
            if (ticks % 5 != 4) return;
            LivingEntity best = null;
            double score = 0.93;
            for (LivingEntity e : Fx.living(p, aim.pos(), RANGE)) {
                if (Shadowed.of(e) != null || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) continue;
                Vec3 to = e.getBoundingBox().getCenter().subtract(aim.pos());
                double s = to.normalize().dot(aim.dir()) + Math.min(0.05, 0.12 / Math.max(1, to.length()));
                if (s > score && p.hasLineOfSight(e)) { score = s; best = e; }
            }
            if (best != null) take(p, side, aim, best);
        }

        @Override public void release(ServerPlayer p, Side side, Aim aim, int ticks) { Fx.sound(p, SoundEvents.WARDEN_AMBIENT, 0.3f, 1.2f); }
    }

    /** One of them. Returns whether they became a shadow. */
    public static boolean take(ServerPlayer p, Side side, Aim aim, LivingEntity e) {
        Vec3 at = e.getBoundingBox().getCenter();
        Net.beam(p, Fx.nozzle(p, aim), at, 0xE0100818, 0.05f, 8);
        Fx.puff(p, ParticleTypes.SQUID_INK, at, 16, 0.3, 0.02);
        if (e.getMaxHealth() >= BOSS && !(e instanceof Player)) {
            Shock.hurt(p, e, 5);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), p);
            return false;
        }
        if (mine(p).size() >= MOST) {
            p.displayClientMessage(Component.translatable("message.herovr.enough_shadows"), true);
            return false;
        }
        Shadowed.take(p, e, e instanceof Player ? PLAYER_LASTS : LASTS);
        Fx.sound(p, at, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.5f);
        Fx.sound(p, at, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
        Net.buzz(p, side.ordinal(), 0.3f, 1f);
        Awards.give(p, "shadows");
        return true;
    }

    private static List<LivingEntity> mine(ServerPlayer p) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(80), e -> {
            Shadowed s = Shadowed.of(e);
            return s != null && s.by().equals(p.getUUID());
        });
    }

    /** Everyone you've taken gets up again. */
    static final class Release extends Ability {
        Release() { super(HeroVR.id("release_shadows"), Kind.TAP, 20); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            var all = mine(p);
            for (LivingEntity e : all) {
                Shadowed.release(e);
                Fx.puff(p, ParticleTypes.SQUID_INK, e.position().add(0, 0.2, 0), 12, 0.4, 0.05);
            }
            Fx.sound(p, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 1f);
            p.displayClientMessage(Component.translatable("message.herovr.released", all.size()), true);
        }
    }

    /** You go black yourself. In the dark that also makes you hard to hurt and to notice. */
    static final class Shade extends Ability {
        Shade() { super(HeroVR.id("shade_form"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            if (!on) p.removeEffect(MobEffects.NIGHT_VISION);
            Fx.puff(p, ParticleTypes.SQUID_INK, p.position().add(0, 1, 0), 30, 0.35, 0.03);
            Fx.sound(p, on ? SoundEvents.WARDEN_AMBIENT : SoundEvents.WARDEN_HEARTBEAT, 0.7f, on ? 0.8f : 1.3f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            MobEffectInstance now = p.getEffect(MobEffects.NIGHT_VISION);
            if (now == null || now.getDuration() < 230) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
            if (p.tickCount % 4 == 0) p.serverLevel().sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.3, 0.05, 0.3, 0);
        }
    }

    /** In shade form, away from bright light. */
    static boolean dark(ServerPlayer p) { return dev.herovr.gear.Loadout.of(p).isOn(Abilities.SHADE_FORM) && p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7; }
}
