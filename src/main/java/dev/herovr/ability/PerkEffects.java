package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Perk;
import dev.herovr.gear.Upgrades;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** What the perks in the upgrade trees do (gear/Perk). */
public final class PerkEffects {
    private PerkEffects() {}

    /** One perk setting off another would never end. */
    private static boolean busy;

    /** A power of something upgraded hit someone, for this much. */
    public static void hit(ServerPlayer p, Entity who, float damage) {
        var perks = Upgrades.boost().perks();
        if (busy || perks.isEmpty() || !(who instanceof LivingEntity e) || e == p) return;
        busy = true;
        try { perks.forEach((k, level) -> { if (k.onHit()) hit(p, e, damage, k, level); }); } finally { busy = false; }
    }

    private static boolean now(ServerPlayer p, LivingEntity e, Perk k, int wait) { return PowerServer.ready(p, HeroVR.id("perk/" + k.key() + "/" + e.getId()), wait); }

    private static void hit(ServerPlayer p, LivingEntity e, float damage, Perk k, int level) {
        Vec3 at = e.getBoundingBox().getCenter();
        switch (k) {
            case BURN -> e.igniteForSeconds(3 * level);
            case FREEZE -> { effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, level); e.setTicksFrozen(Math.max(e.getTicksFrozen(), 100 + 80 * level)); Fx.puff(p, ParticleTypes.SNOWFLAKE, at, 6, 0.3, 0.03); }
            case POISON -> effect(e, e.isInvertedHealAndHarm() ? MobEffects.WITHER : MobEffects.POISON, 60 + 40 * level, level - 1); // the undead don't mind poison
            case WEAKEN -> { effect(e, MobEffects.WEAKNESS, 100, level - 1); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 0); }
            case LEECH -> p.heal(Math.min(1 + level, damage * 0.08f * level));
            case STUN -> { if (now(p, e, k, 60)) { effect(e, MobEffects.MOVEMENT_SLOWDOWN, 10 + 10 * level, 6); Fx.puff(p, ParticleTypes.CRIT, at.add(0, e.getBbHeight() * 0.6, 0), 8, 0.25, 0.1); } }
            case KNOCK -> { if (now(p, e, k, 10)) Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.5 + 0.4 * level).add(0, 0.2, 0)); }
            case PULL -> { if (now(p, e, k, 20)) { Vec3 to = p.position().subtract(e.position()); if (to.length() > 3) Shock.shove(e, to.normalize().scale(0.4 + 0.3 * level).add(0, 0.2, 0)); } }
            case MARK -> {
                if (e.hasEffect(MobEffects.GLOWING)) { e.invulnerableTime = 0; e.hurt(p.damageSources().playerAttack(p), damage * 0.12f * level); }
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, false, false), p);
            }
            case CHAIN -> {
                if (!now(p, e, k, 10)) return;
                Vec3 from = at;
                int left = level;
                for (LivingEntity o : Fx.living(p, at, 5)) {
                    if (o == e || left-- <= 0) continue;
                    Vec3 to = o.getBoundingBox().getCenter();
                    Fx.zigzag(p, from, to, 0xBFE4FF);
                    Shock.hurt(p, o, Math.min(8, damage * 0.4f) / Upgrades.power());
                    from = to;
                }
            }
            case BLAST -> {
                if (!now(p, e, k, 15)) return;
                Fx.puff(p, ParticleTypes.EXPLOSION, at, 1, 0, 0);
                for (LivingEntity o : Fx.living(p, at, 2 + level * 0.5)) if (o != e) { Shock.hurt(p, o, Math.min(8, damage * 0.4f) / Upgrades.power()); Shock.shove(o, ShieldBlock.flat(o.position().subtract(e.position())).scale(0.5).add(0, 0.2, 0)); }
            }
            default -> {}
        }
    }

    private static void effect(LivingEntity e, Holder<MobEffect> what, int ticks, int level) { e.addEffect(new MobEffectInstance(what, ticks, level, false, true)); }

    /** What you have from wearing things. */
    static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0) return;
        Loadout l = Loadout.of(p);
        for (GearSlot s : GearSlot.values()) {
            var perks = s == GearSlot.SUIT && !l.suited() ? java.util.Map.<Perk, Integer>of() : Upgrades.perks(l.gear(s));
            var id = HeroVR.id("fit/" + s.name().toLowerCase(java.util.Locale.ROOT));
            Fx.modify(p, Attributes.ARMOR, id, (perks.containsKey(Perk.PLATING) ? 2 : 0) + (perks.containsKey(Perk.BULWARK) ? 3 : 0), AttributeModifier.Operation.ADD_VALUE);
            Fx.modify(p, Attributes.KNOCKBACK_RESISTANCE, id, perks.containsKey(Perk.BULWARK) ? 0.1 : 0, AttributeModifier.Operation.ADD_VALUE);
            Fx.modify(p, Attributes.MAX_HEALTH, id, perks.containsKey(Perk.HEART) ? 2 : 0, AttributeModifier.Operation.ADD_VALUE);
            Fx.modify(p, Attributes.MOVEMENT_SPEED, id, perks.containsKey(Perk.SWIFT) ? 0.08 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            perks.forEach((k, level) -> {
                switch (k) {
                    case JUMP -> own(p, MobEffects.JUMP, level - 1);
                    case HASTE -> own(p, MobEffects.DIG_SPEED, level - 1);
                    case GILLS -> own(p, MobEffects.WATER_BREATHING, 0);
                    case FIREPROOF -> own(p, MobEffects.FIRE_RESISTANCE, 0);
                    case FEATHER -> PowerServer.cushion(p, 15);
                    case REGEN -> { if (p.tickCount % (level > 1 ? 50 : 100) == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1); }
                    default -> {}
                }
            });
        }
    }

    private static void own(ServerPlayer p, Holder<MobEffect> what, int level) {
        var now = p.getEffect(what);
        if (now == null || now.getAmplifier() < level || now.getAmplifier() == level && now.getDuration() < 30) p.addEffect(new MobEffectInstance(what, 60, level, true, false, false));
    }
}
