package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Time. */
public final class ChronoAbilities {
    private ChronoAbilities() {}

    static final int GLOW = 0x7CF5C4;
    /** How far back, in ticks, and how often it's written down. */
    private static final int BACK = 100, EVERY = 2;

    private record Moment(Vec3 at, float yaw, float pitch, float health, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> where) {}

    private static final Map<UUID, Deque<Moment>> PAST = new HashMap<>();
    /** Things stopped in time, and until when. */
    private static final Map<Entity, Long> LOCKED = new WeakHashMap<>();

    /** Every tick for everyone; only those with the gauntlet have a past. */
    static void remember(ServerPlayer p) {
        if (!Loadout.of(p).wears(ModContent.CHRONO_GAUNTLET.get())) { PAST.remove(p.getUUID()); return; }
        if (p.level().getGameTime() % EVERY != 0) return;
        Deque<Moment> d = PAST.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        d.addLast(new Moment(p.position(), p.getYRot(), p.getXRot(), p.getHealth(), p.level().dimension()));
        while (d.size() > BACK / EVERY) d.removeFirst();
    }

    static void forget(ServerPlayer p) { PAST.remove(p.getUUID()); }

    /** Where you'd go back to, or null. */
    public static Vec3 past(ServerPlayer p) {
        Deque<Moment> d = PAST.get(p.getUUID());
        return d == null || d.isEmpty() || d.peekFirst().where != p.level().dimension() ? null : d.peekFirst().at;
    }

    static final class Rewind extends Ability {
        Rewind() { super(HeroVR.id("rewind"), Kind.TAP, 240); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (past(p) == null) {
                p.displayClientMessage(Component.translatable("message.herovr.no_past"), true);
                return;
            }
            List<Moment> way = new ArrayList<>(PAST.get(p.getUUID()));
            Moment then = way.get(0);
            var dust = Fx.dust(Fx.color(p, side, GLOW), 1.1f);
            for (Moment m : way) if (m.where == then.where) Fx.puff(p, dust, m.at.add(0, 1, 0), 2, 0.15, 0);
            boolean vr = dev.herovr.vr.VR.isVR(p);
            p.teleportTo(p.serverLevel(), then.at.x, then.at.y, then.at.z, vr ? p.getYRot() : then.yaw, vr ? p.getXRot() : then.pitch);
            if (p.getHealth() < then.health) p.setHealth(then.health);
            p.clearFire();
            PowerServer.cushion(p, 60);
            SetPowers.jumped(p);
            PAST.remove(p.getUUID());
            Fx.sound(p, then.at, SoundEvents.BEACON_DEACTIVATE, 1f, 1.7f);
            Fx.sound(p, then.at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f);
            Net.buzz(p, 2, 0.4f, 0.6f);
        }
    }

    /** One creature, or a shot on its way, stands still for a while. */
    static final class Lock extends Ability {
        Lock() { super(HeroVR.id("time_lock"), Kind.TAP, 60); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 30, 0.7);
            int color = Fx.color(p, side, GLOW);
            Net.beam(p, aim.pos(), hit.at(), 0xD0000000 | color, 0.03f, 7);
            Fx.sound(p, hit.at(), SoundEvents.NOTE_BLOCK_HAT.value(), 1f, 0.6f);
            if (hit.entity() == null) return;
            Entity e = hit.entity();
            int ticks = e instanceof LivingEntity l && l.getMaxHealth() >= 100 ? 40 : 120;
            if (e instanceof Player o) {
                o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(60), 9), p);
                o.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, dev.herovr.gear.Upgrades.last(60), 4), p);
                ticks = 60;
            } else lock(e, ticks);
            Fx.sound(p, hit.at(), SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.9f);
            int last = ticks;
            Later.repeat(p, 4, n -> { // a clock's worth of dots going round
                if (e.isRemoved() || !(e instanceof Player) && !locked(e)) return false;
                Vec3 c = e.getBoundingBox().getCenter();
                double r = 0.4 + e.getBbWidth() * 0.7;
                for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; Fx.puff(p, Fx.dust(i == n % 12 ? 0xFFFFFF : color, 0.7f), c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0, 0); }
                if (n % 5 == 0) Fx.sound(p, c, SoundEvents.NOTE_BLOCK_HAT.value(), 0.5f, n % 10 == 0 ? 1.6f : 1.3f);
                return n * 4 < last;
            });
        }
    }

    public static void lock(Entity e, int ticks) { LOCKED.put(e, e.level().getGameTime() + ticks); }
    public static boolean locked(Entity e) { return e.level().getGameTime() < LOCKED.getOrDefault(e, 0L); }

    /** The server decides; a creature that doesn't tick there doesn't go anywhere. Dying still works. */
    public static void tick(EntityTickEvent.Pre e) {
        if (LOCKED.isEmpty() || e.getEntity().level().isClientSide || !LOCKED.containsKey(e.getEntity())) return;
        Entity it = e.getEntity();
        if (!locked(it) || it instanceof LivingEntity l && l.isDeadOrDying()) LOCKED.remove(it);
        else {
            if (it.invulnerableTime > 0) it.invulnerableTime--;
            e.setCanceled(true);
        }
    }

    public static void clear() { LOCKED.clear(); PAST.clear(); }
}
