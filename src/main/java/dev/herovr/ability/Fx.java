package dev.herovr.ability;

import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Small things the powers share. */
final class Fx {
    private Fx() {}

    static int color(ServerPlayer p, GearSlot slot, int fallback) { return GearItem.glow(Loadout.of(p), slot, fallback); }
    static int color(ServerPlayer p, Side side, int fallback) { return color(p, GearSlot.wrist(side), fallback); }
    static DustParticleOptions dust(int color, float size) { return new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), size); }

    static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) { sound(p, p.position(), s, volume, pitch); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent s, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch); }

    static void puff(ServerPlayer p, ParticleOptions what, Vec3 at, int n, double spread, double speed) {
        p.serverLevel().sendParticles(what, at.x, at.y, at.z, n, spread, spread, spread, speed);
    }

    /** The same, but seen from as far as there's anything to see. */
    static void far(ServerPlayer p, ParticleOptions what, Vec3 at, int n, double spread, double speed) {
        for (ServerPlayer o : p.serverLevel().players()) p.serverLevel().sendParticles(o, what, true, at.x, at.y, at.z, n, spread, spread, spread, speed);
    }

    /** One particle flying that way. */
    static void fly(ServerPlayer p, ParticleOptions what, Vec3 at, Vec3 v) { p.serverLevel().sendParticles(what, at.x, at.y, at.z, 0, v.x, v.y, v.z, 1); }

    static Vec3 jitter(RandomSource r, double k) { return new Vec3(r.nextGaussian() * k, r.nextGaussian() * k, r.nextGaussian() * k); }

    /** Where a stream starts: at a real hand, or without one a little ahead, so it doesn't fill your screen. */
    static Vec3 nozzle(ServerPlayer p, Aim aim) { return aim.pos().add(aim.dir().scale(VR.isVR(p) ? 0.25 : 0.9)); }

    static List<LivingEntity> living(ServerPlayer p, Vec3 at, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : Shock.near(p, at, radius * dev.herovr.gear.Upgrades.wide())) if (e instanceof LivingEntity l) out.add(l);
        return out;
    }

    /** Lightning between two points. */
    static void zigzag(ServerPlayer p, Vec3 a, Vec3 b, int color) {
        int n = (int) Math.clamp(a.distanceTo(b) / 1.3, 2, 12);
        Vec3 last = a;
        for (int i = 1; i <= n; i++) {
            Vec3 next = i == n ? b : a.lerp(b, i / (double) n).add(jitter(p.getRandom(), 0.22));
            Net.beam(p, last, next, 0xF0000000 | color, 0.035f, 7);
            last = next;
        }
    }

    /** Keeps a modifier on a player (amount 0 = takes it off). They don't survive death, so call it every tick. */
    static void modify(ServerPlayer p, Holder<Attribute> attr, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        var a = p.getAttribute(attr);
        if (a == null) return;
        var now = a.getModifier(id);
        if (now != null && now.amount() == amount) return;
        a.removeModifier(id);
        if (amount != 0) a.addTransientModifier(new AttributeModifier(id, amount, op));
    }
}
