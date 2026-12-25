package dev.herovr.ability;

import dev.herovr.HeroVR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

final class BodyAbilities {
    private BodyAbilities() {}

    /** Hover flight: jump to rise, sneak to sink. The movement is in client/Flight. */
    static final class Levitate extends Ability {
        Levitate() { super(HeroVR.id("levitate"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.3f, on ? 1.6f : 1.1f);
            PowerServer.cushion(p, 100);
        }

        @Override
        public void onTick(ServerPlayer p) {
            PowerServer.cushion(p, 60);
            if (!p.onGround() && p.tickCount % 5 == 0)
                p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY(), p.getZ(), 3, 0.3, 0.1, 0.3, 0.02);
        }
    }

    /** See in the dark; the outlines around creatures are drawn only for you (client/HeroVision). */
    static final class HeroVision extends Ability {
        HeroVision() { super(HeroVR.id("hero_vision"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            if (!on) p.removeEffect(MobEffects.NIGHT_VISION);
            p.playNotifySound(SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 1f, on ? 1.4f : 0.9f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            MobEffectInstance now = p.getEffect(MobEffects.NIGHT_VISION);
            if (now == null || now.getDuration() < 230) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
        }
    }
}
