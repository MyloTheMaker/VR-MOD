package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.net.Net;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Suiting up and down. What it means to be suited is in Loadout.gear (powers), Suits (name) and client/suit (looks). */
final class SuitUp extends Ability {
    SuitUp() { super(HeroVR.id("suit_up"), Kind.TOGGLE, 0); }

    /** A mechanical suit has to come first; Mechs switches this on once it's all there. */
    @Override
    public boolean canToggle(ServerPlayer p, boolean on) {
        if (!on || !Mechs.is(p)) return true;
        Mechs.call(p);
        return false;
    }

    @Override public void onTick(ServerPlayer p) { Mechs.tick(p); }

    @Override
    public void toggled(ServerPlayer p, boolean on) {
        if (on && Mechs.is(p)) { Mechs.on(p); return; }
        if (!on && Mechs.off(p)) return;
        PowerServer.cushion(p, 40); // changing in mid-air shouldn't drop you
        var level = p.serverLevel();
        int glow = GearItem.colors(Loadout.of(p).own(GearSlot.SUIT)).glow();
        var dust = new DustParticleOptions(Vec3.fromRGB24(glow).toVector3f(), 1.1f);
        double h = p.getBbHeight(), w = p.getBbWidth();
        for (int i = 0; i < 48; i++) { // a spiral from your feet up
            double a = i * 0.55, y = h * i / 48;
            level.sendParticles(dust, p.getX() + Math.cos(a) * w, p.getY() + y, p.getZ() + Math.sin(a) * w, 1, 0.02, 0.02, 0.02, 0);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + h / 2, p.getZ(), 24, w * 0.6, h * 0.35, w * 0.6, 0.15);
        level.playSound(null, p.blockPosition(), on ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1f, on ? 1.2f : 0.9f);
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, on ? 0.5f : 0.2f, 1.8f);
        Net.buzz(p, 2, 0.3f, 0.8f);
        if (on) Awards.give(p, "super_suit");
    }
}
