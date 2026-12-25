package dev.herovr.ability;

import dev.herovr.gear.Awards;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.net.Net;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fighting with gear on fills the hero meter. Once it's full you can let it all out: for a while everything hits
 * harder and recharges twice as fast.
 */
public final class HeroMeter {
    private HeroMeter() {}

    public static final float FULL = 100;
    public static final int LASTS = 20 * 15;

    private static final class State { float value; long until; float sent = -1; }

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** Your own, as the server last said. Only used on the client. */
    public static float mine;
    public static int left;

    public static boolean surging(Player p) {
        if (!(p instanceof ServerPlayer)) return left > 0;
        State s = STATES.get(p.getUUID());
        return s != null && p.level().getGameTime() < s.until;
    }

    public static float value(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null ? 0 : s.value; }

    /** Any glow color you wear. */
    public static int color(Loadout l) {
        for (GearSlot s : GearSlot.values()) if (l.item(s) != null) return GearItem.colors(l.gear(s)).glow();
        return 0xFFD75A;
    }

    /** This player hurt someone. Returns what the damage becomes. */
    static float hit(ServerPlayer p, LivingEntity e, float damage) {
        if (Loadout.of(p).isBare() || damage <= 0) return damage;
        boolean surging = surging(p);
        if (surging) damage *= 1.5f; else add(p, 1 + Math.min(9, damage * 0.8f));
        if (damage >= 4 && PowerServer.ready(p, dev.herovr.HeroVR.id("word/" + e.getId()), 7))
            Net.show(e, new Net.Show(Net.Show.WORD, e.getId(), e.position().add(0, e.getBbHeight() * 0.85, 0), Vec3.ZERO, surging ? 0xFFD23C : color(Loadout.of(p)), damage));
        return damage;
    }

    public static void add(ServerPlayer p, float v) {
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        boolean was = s.value >= FULL;
        s.value = Math.min(FULL, s.value + v);
        if (!was && s.value >= FULL) {
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
            Net.buzz(p, 2, 0.25f, 0.5f);
        }
    }

    /** From the network: let it out. */
    public static boolean surge(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.value < FULL || !p.isAlive() || p.isSpectator() || Loadout.of(p).isBare()) return false;
        s.value = 0;
        s.until = p.level().getGameTime() + LASTS;
        PowerServer.rest(p);
        p.heal(8);
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, LASTS, 0, true, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LASTS, 0, true, false, false));
        Vec3 c = p.position().add(0, p.getScale(), 0);
        for (Entity e : Shock.near(p, c, 6)) if (e instanceof LivingEntity) Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(1.3).add(0, 0.4, 0));
        int color = color(Loadout.of(p));
        Net.show(p, new Net.Show(Net.Show.RING, p.getId(), p.position().add(0, 0.15, 0), new Vec3(0, 1, 0), color, 7));
        Net.show(p, new Net.Show(Net.Show.RING, p.getId(), c, new Vec3(0, 1, 0), 0xFFFFFF, 4.5f));
        Fx.puff(p, ParticleTypes.FLASH, c, 1, 0, 0);
        for (int i = 0; i < 40; i++) Fx.fly(p, ParticleTypes.END_ROD, c, Fx.jitter(p.getRandom(), 1).normalize().scale(0.4));
        Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.5f, 1.3f);
        Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1f, 0.7f);
        Net.buzz(p, 2, 0.6f, 1f);
        Awards.give(p, "surge");
        return true;
    }

    public static void tick(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        int left = (int) Math.max(0, s.until - p.level().getGameTime());
        if (left > 0) {
            var dust = Fx.dust(color(Loadout.of(p)), 1.2f);
            for (int i = 0; i < 2; i++) { double a = p.getRandom().nextDouble() * Math.PI * 2; Fx.fly(p, dust, p.position().add(Math.cos(a) * 0.55, p.getRandom().nextDouble() * 1.7, Math.sin(a) * 0.55), new Vec3(0, 0.12, 0)); }
            if (p.tickCount % 5 == 0) Fx.puff(p, ParticleTypes.END_ROD, p.position().add(0, 0.8, 0), 1, 0.35, 0.02);
        }
        float now = s.value + left * 1000; // changes when either does
        if (now != s.sent && p.tickCount % 4 == 0) { s.sent = now; Net.meter(p, s.value, left); }
    }

    static void forget(ServerPlayer p) { STATES.remove(p.getUUID()); }
}
