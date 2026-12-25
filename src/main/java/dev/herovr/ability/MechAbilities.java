package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What only mechanical suits have. */
final class MechAbilities {
    private MechAbilities() {}

    /** Never on a button: these are only here so calling each kind of suit has its own movement (client/anim). */
    static final class Call extends Ability {
        Call(String kind) { super(HeroVR.id("mech_call_" + kind), Kind.TAP, 0); }
    }

    static final class Faceplate extends Ability {
        Faceplate() { super(HeroVR.id("faceplate"), Kind.TOGGLE, 0); }
        @Override public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, p.getEyePosition(), on ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, 0.5f, 1.7f); }
    }

    /** Hold: half a second to charge, then three seconds of beam out of your chest, wherever you look. */
    static final class ChestBeam extends Ability {
        static final int CHARGE = 10, LASTS = 70;
        ChestBeam() { super(HeroVR.id("chest_beam"), Kind.HOLD, 100); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > LASTS) return;
            double s = p.getScale();
            Vec3 look = p.getLookAngle(), chest = p.position().add(0, (p.isCrouching() ? 0.95 : 1.18) * s, 0).add(look.scale(0.45 * s));
            if (ticks < CHARGE) {
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, chest, 2, 0.1 * s, 0.02);
                if (ticks % 3 == 1) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 0.8f, 1.2f + ticks * 0.08f);
                return;
            }
            if (ticks == CHARGE) { Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.6f); Net.buzz(p, 2, 0.3f, 1f); }
            Ray hit = Ray.cast(p, new Aim(chest, look), 40, 0.5);
            int color = Fx.color(p, GearSlot.SUIT, 0x7FE9FF);
            Net.beam(p, chest, hit.at(), 0xA0000000 | color, 0.13f, 2);
            Net.beam(p, chest, hit.at(), 0xF0FFFFFF, 0.05f, 2);
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, hit.at(), 4, 0.15, 0.3);
            if (ticks % 4 == 0) {
                if (hit.entity() instanceof LivingEntity e) { Shock.hurt(p, e, 5); Shock.shove(e, look.scale(0.35).add(0, 0.06, 0)); }
                Fx.sound(p, SoundEvents.GUARDIAN_ATTACK, 0.5f, 1.8f);
                Net.buzz(p, 2, 0.1f, 0.4f);
            }
        }
    }
}
