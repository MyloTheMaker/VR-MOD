package dev.herovr.ability;

import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What gear does just by being worn, and most of the full-set bonuses. */
public final class SetPowers {
    private SetPowers() {}

    private record Went(Vec3 at, Vec3 v) {}

    private static final Map<UUID, Went> MOVED = new HashMap<>();

    /** Blocks per tick, measured: the server doesn't know a player's own speed otherwise. */
    static double speed(ServerPlayer p) {
        Went w = MOVED.get(p.getUUID());
        return w == null ? 0 : w.v.length();
    }

    /** The same with a direction. */
    public static Vec3 velocity(ServerPlayer p) {
        Went w = MOVED.get(p.getUUID());
        return w == null ? Vec3.ZERO : w.v;
    }

    /** Teleported: that wasn't speed. */
    public static void jumped(ServerPlayer p) { MOVED.remove(p.getUUID()); }

    public static void tick(ServerPlayer p) {
        Hammer.tick(p);
        NorseAbilities.tick(p);
        PrizeBox.bump(p);
        Went last = MOVED.get(p.getUUID());
        Vec3 v = last == null ? Vec3.ZERO : p.position().subtract(last.at);
        MOVED.put(p.getUUID(), new Went(p.position(), v.length() > 8 ? Vec3.ZERO : v));
        ChronoAbilities.remember(p);
        HeroMeter.tick(p);
        Loadout l = Loadout.of(p);
        if (l.gear(GearSlot.HEAD).is(ModContent.EMBER_MASK.get())) p.clearFire();
        if (l.gear(GearSlot.HEAD).is(ModContent.TIDE_MASK.get()) && p.isUnderWater()) {
            MobEffectInstance now = p.getEffect(MobEffects.CONDUIT_POWER);
            if (now == null || now.getDuration() < 60) p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 260, 0, true, false, false));
        }
        if (p.tickCount % 30 == 0 && p.isInWaterRainOrBubble() && p.getHealth() < p.getMaxHealth() && GearSet.RIPTIDE.worn(l)) {
            p.heal(1);
            Fx.puff(p, ParticleTypes.HEART, p.position().add(0, 2, 0), 1, 0.2, 0);
        }
    }

    /** The loadout changed: say so when a set is complete. */
    public static void changed(ServerPlayer p, Loadout before, Loadout after) {
        for (GearSet s : GearSet.values()) {
            if (!s.worn(after) || s.worn(before)) continue;
            p.displayClientMessage(Component.translatable("message.herovr.full_set", s.label(), s.bonus()), true);
            Fx.sound(p, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.5f);
            Awards.give(p, "full_set");
        }
    }

    public static void hurt(LivingIncomingDamageEvent e) {
        if (e.getSource().getEntity() != null && Infected.allied(e.getSource().getEntity(), e.getEntity())) { e.setCanceled(true); return; } // they're on your side
        e.setAmount(Symbiotes.hurt(e.getEntity(), e.getSource(), e.getAmount()));
        if (e.getEntity() instanceof ServerPlayer p) {
            Loadout l = Loadout.of(p);
            if (e.getSource().is(DamageTypeTags.IS_FIRE) && l.gear(GearSlot.HEAD).is(ModContent.EMBER_MASK.get()) || BulwarkAbilities.stops(p, e.getSource())
                || l.isOn(Abilities.RAINBOW_RUSH) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || SecondAbilities.dodging(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                e.setCanceled(true);
                return;
            }
            if (!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && HeroAbilities.takes(p, e.getSource().getEntity())) { e.setCanceled(true); return; }
            if (!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && SuitAbilities.counters(p, e.getSource().getEntity())) { e.setCanceled(true); return; }
            Mechs.hurt(p, e);
            if (e.isCanceled()) return;
            if (l.isOn(Abilities.FLAME_AURA) && e.getSource().getDirectEntity() instanceof LivingEntity by && by != p) by.igniteForSeconds(5);
            if (UmbralAbilities.dark(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setAmount(e.getAmount() * 0.5f);
            if (GearSet.BULWARK.worn(l) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setAmount(e.getAmount() * 0.7f);
        }
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            Loadout l = Loadout.of(p);
            boolean hidden = l.isOn(Abilities.VANISH);
            LivingEntity v = e.getEntity();
            if (GearSet.DUSK.worn(l) && (hidden || ShieldBlock.flat(v.getLookAngle()).dot(ShieldBlock.flat(v.position().subtract(p.position()))) > 0.4)) {
                e.setAmount(e.getAmount() * 2);
                Fx.puff(p, ParticleTypes.CRIT, v.getBoundingBox().getCenter(), 14, 0.3, 0.3);
                Fx.sound(p, v.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.8f);
            }
            if (hidden) PowerServer.toggle(p, Abilities.VANISH);
            e.setAmount(HeroMeter.hit(p, v, e.getAmount()));
            Symbiotes.fought(p, e.getAmount());
            CoreAbilities.struck(p, v, e.getAmount());
        }
    }

    /** Nobody finds a vanished player, and a shade in the dark only from close by. */
    public static void target(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() != null && Infected.allied(e.getEntity(), e.getNewAboutToBeSetTarget())) { e.setCanceled(true); return; }
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && (Loadout.of(p).isOn(Abilities.VANISH) || UmbralAbilities.dark(p) && e.getEntity().distanceTo(p) > 8 || TechAbilities.faking(e.getEntity(), p))) e.setCanceled(true);
    }

    public static void forget(ServerPlayer p) { ChronoAbilities.forget(p); TechAbilities.forget(p); dev.herovr.entity.Rift.close(p.getUUID()); MOVED.remove(p.getUUID()); }
}
