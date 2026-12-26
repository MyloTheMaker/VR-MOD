package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Two powers each for the special suits. */
final class SuitAbilities {
    private SuitAbilities() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    /** Most of them are just a button. */
    private abstract static class Tap extends Ability {
        Tap(String id, int cooldown) { super(HeroVR.id(id), Kind.TAP, cooldown); }
    }

    private static int glow(ServerPlayer p, int fallback) { return Fx.color(p, GearSlot.SUIT, fallback); }
    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }
    private static void effect(ServerPlayer p, LivingEntity e, Holder<MobEffect> what, int ticks, int level) { e.addEffect(new MobEffectInstance(what, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), p); }
    private static void ring(ServerPlayer p, Vec3 at, int color, double size) { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at, UP, color, (float) size)); }
    private static void spike(ServerPlayer p, Vec3 at, Vec3 lean, int color, double tall) { Net.show(p, new Net.Show(Net.Show.SPIKE, p.getId(), at, lean, color, (float) tall)); }

    /** Enemies in front of you, nearest first. */
    private static List<LivingEntity> ahead(ServerPlayer p, Vec3 from, Vec3 dir, double range, double wide, int most) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : Fx.living(p, from, range)) {
            Vec3 to = middle(e).subtract(from);
            if ((to.length() < 1.6 || to.normalize().dot(dir) > wide) && p.hasLineOfSight(e)) out.add(e);
        }
        out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        return out.size() > most ? new ArrayList<>(out.subList(0, most)) : out;
    }

    /** The ground at or under a spot. */
    private static Vec3 ground(ServerPlayer p, Vec3 at) {
        var hit = p.level().clip(new ClipContext(at.add(0, 1.2, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** Puts you as far along as there's room for you, without going through walls. Where you were comes back. */
    private static Vec3 blink(ServerPlayer p, double range) {
        Vec3 from = p.position(), d = p.getLookAngle(), eye = p.getEyePosition();
        var wall = p.level().clip(new ClipContext(eye, eye.add(d.scale(range * dev.herovr.gear.Upgrades.range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        for (double far = wall.getLocation().distanceTo(eye); far > 0.8; far -= 0.4) {
            Vec3 to = from.add(d.scale(far));
            for (double up = 0; up <= 1; up += 0.5) if (p.level().noCollision(p, p.getBoundingBox().move(to.add(0, up, 0).subtract(from)))) {
                p.teleportTo(p.serverLevel(), to.x, to.y + up, to.z, p.getYRot(), p.getXRot());
                SetPowers.jumped(p);
                PowerServer.cushion(p, 60);
                return from;
            }
        }
        return from;
    }

    /** Everyone between two spots. */
    private static List<LivingEntity> between(ServerPlayer p, Vec3 a, Vec3 b, double wide) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : Fx.living(p, a.lerp(b, 0.5), a.distanceTo(b) / 2 + 2)) {
            var box = e.getBoundingBox().inflate(wide);
            if (box.contains(a) || box.clip(a, b).isPresent()) out.add(e);
        }
        return out;
    }

    // ---------------------------------------------------------------- symbiote

    /** Up to six at once are dragged to you. */
    static final class Tendrils extends Tap {
        Tendrils() { super("tendrils", 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.SLIME_ATTACK, 1f, 0.6f);
            var all = ahead(p, p.getEyePosition(), p.getLookAngle(), 14, 0.45, 6);
            if (all.isEmpty()) Net.show(p, new Net.Show(Net.Show.TENDRIL, p.getId(), Ray.cast(p, aim, 10, 0.3).at(), Vec3.ZERO, 0x0E1214, 14));
            for (LivingEntity e : all) Net.show(p, new Net.Show(Net.Show.TENDRIL, p.getId(), middle(e), Vec3.ZERO, 0x0E1214, 16));
            Later.repeat(p, 1, n -> {
                if (n < 4) return true;
                Vec3 to = p.position().add(ShieldBlock.flat(p.getLookAngle()).scale(1.8 * p.getScale()));
                for (LivingEntity e : all) if (e.isAlive()) {
                    Shock.hurt(p, e, 6);
                    effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 50, 3);
                    if (e.getMaxHealth() < 100) { Vec3 d = to.subtract(e.position()); Shock.shove(e, new Vec3(d.x * 0.22, 0.28 + Math.max(0, d.y * 0.1), d.z * 0.22)); }
                }
                if (!all.isEmpty()) { Fx.sound(p, SoundEvents.SLIME_SQUISH, 1f, 0.5f); Net.buzz(p, 2, 0.25f, 0.9f); }
                return false;
            });
        }
    }

    /** A big bite. Half of what it does comes back to you. */
    static final class Devour extends Tap {
        Devour() { super("devour", 45); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.RAVAGER_ROAR, 0.5f, 1.5f);
            var all = ahead(p, p.getEyePosition(), p.getLookAngle(), 4.2 * p.getScale(), 0.5, 2);
            for (LivingEntity e : all) {
                float before = e.getHealth();
                Shock.hurt(p, e, 14);
                p.heal(Math.max(0, before - e.getHealth()) / 2);
                Vec3 at = middle(e), r = ShieldBlock.flat(p.getLookAngle()).cross(UP);
                for (int i = -2; i <= 2; i++) for (int s = -1; s <= 1; s += 2) // two rows of teeth closing
                    Net.beam(p, at.add(r.scale(i * 0.22)).add(0, s * 0.75, 0), at.add(r.scale(i * 0.2)).add(0, s * 0.12, 0), 0xF0F0F6E0, 0.05f, 6);
                Fx.puff(p, Fx.dust(0x0C1012, 1.4f), at, 18, 0.35, 0);
            }
            if (!all.isEmpty()) { Fx.sound(p, SoundEvents.PLAYER_BURP, 0.7f, 0.6f); Fx.sound(p, SoundEvents.GENERIC_EAT, 1f, 0.6f); Net.buzz(p, 2, 0.2f, 1f); }
        }
    }

    // ---------------------------------------------------------------- titan

    static final class PistonFist extends Ability {
        PistonFist() { super(HeroVR.id("piston_fist"), Kind.HOLD, 20); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks % 3 != 1 || ticks > 60) return;
            Vec3 at = p.getEyePosition(), d = p.getLookAngle();
            Fx.sound(p, SoundEvents.PISTON_EXTEND, 0.8f, 0.7f + 0.15f * (ticks / 3 % 2));
            Net.buzz(p, ticks / 3 % 2, 0.08f, 0.9f);
            boolean any = false;
            for (LivingEntity e : ahead(p, at, d, 4.6 * p.getScale(), 0.7, 4)) {
                Shock.hurt(p, e, 5);
                Shock.shove(e, d.scale(0.12));
                Fx.puff(p, ParticleTypes.CRIT, middle(e), 6, 0.3, 0.3);
                any = true;
            }
            if (any) Fx.sound(p, SoundEvents.IRON_GOLEM_ATTACK, 0.7f, 0.8f);
        }

        /** The last one counts. */
        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            if (ticks < 12) return;
            Vec3 d = p.getLookAngle();
            for (LivingEntity e : ahead(p, p.getEyePosition(), d, 4.8 * p.getScale(), 0.6, 4)) { Shock.hurt(p, e, 10); Shock.shove(e, d.scale(2.4).add(0, 0.6, 0)); Fx.puff(p, ParticleTypes.EXPLOSION, middle(e), 1, 0, 0); }
            Fx.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.8f, 0.8f);
            Net.buzz(p, 2, 0.3f, 1f);
        }
    }

    static final class TitanSlam extends Tap {
        TitanSlam() { super("titan_slam", 120); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Later.repeat(p, 1, n -> {
                if (n < 4) return true;
                double r = (n - 3) * 2.6; // the wave runs outwards
                Vec3 c = p.position();
                for (LivingEntity e : Fx.living(p, c, r + 0.6)) {
                    double far = ShieldBlock.flat(e.position().subtract(c)).length() < 0.01 ? 0 : new Vec3(e.getX() - c.x, 0, e.getZ() - c.z).length();
                    if (far < r - 2.6 || !e.onGround() && e.getY() - c.y > 2.5) continue;
                    Shock.hurt(p, e, 14 - n);
                    Shock.shove(e, ShieldBlock.flat(e.position().subtract(c)).scale(0.7).add(0, 0.85, 0));
                }
                for (int i = 0; i < 20; i++) {
                    double a = i * Math.PI / 10;
                    Vec3 at = ground(p, c.add(Math.cos(a) * r, 0, Math.sin(a) * r));
                    if (at == null) continue;
                    var under = p.level().getBlockState(net.minecraft.core.BlockPos.containing(at.subtract(0, 0.2, 0)));
                    if (!under.isAir()) p.serverLevel().sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.1, at.z, 8, 0.4, 0.2, 0.4, 0.3);
                }
                if (n == 4) { ring(p, c.add(0, 0.2, 0), glow(p, 0xFF7A3A), 10); Fx.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.6f); Fx.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.6f); Net.buzz(p, 2, 0.5f, 1f); }
                return n < 7;
            });
        }
    }

    // ---------------------------------------------------------------- phantom

    /** Through everyone in the way. They notice a moment later. */
    static final class PhaseStrike extends Tap {
        PhaseStrike() { super("phase_strike", 60); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 eye = p.position().add(0, p.getBbHeight() * 0.6, 0), from = blink(p, 13), to = p.position();
            if (to.distanceTo(from) < 0.1) to = from.add(p.getLookAngle().scale(4)); // no room: it still cuts
            Vec3 end = to.add(0, p.getBbHeight() * 0.6, 0);
            var hit = between(p, eye, end, 0.9);
            int color = glow(p, 0x9FE8E0);
            for (int i = 0; i < 8; i++) Fx.puff(p, ParticleTypes.SMOKE, eye.lerp(end, i / 8.0), 4, 0.25, 0.01);
            Net.beam(p, eye, end, 0x90000000 | color, 0.06f, 8);
            Fx.sound(p, from, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.7f);
            Later.repeat(p, 1, n -> {
                if (n < 5) return true;
                for (LivingEntity e : hit) if (e.isAlive()) {
                    Shock.hurt(p, e, 12);
                    Vec3 m = middle(e), s = Fx.jitter(p.getRandom(), 1).normalize().scale(1.1);
                    Net.beam(p, m.add(s), m.subtract(s), 0xF0FFFFFF, 0.04f, 5);
                    Fx.sound(p, m, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 1.4f);
                }
                return false;
            });
        }
    }

    static final class EmpPulse extends Tap {
        EmpPulse() { super("emp_pulse", 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position().add(0, 1, 0);
            int color = glow(p, 0x9FE8E0);
            for (int i = 1; i <= 3; i++) ring(p, c.add(0, i * 0.4 - 0.8, 0), color, 10 - i);
            for (LivingEntity e : Fx.living(p, c, 10)) {
                Shock.hurt(p, e, 4);
                effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 80, 6);
                effect(p, e, MobEffects.WEAKNESS, 120, 1);
                if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, middle(e), 12, 0.3, 0.2);
            }
            // shots fall out of the air
            for (Entity e : Shock.near(p, c, 10)) if (e instanceof net.minecraft.world.entity.projectile.Projectile pr && pr.getOwner() != p) { pr.setDeltaMovement(0, -0.2, 0); pr.hurtMarked = true; }
            Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 1.2f, 1.6f);
            Fx.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.9f);
            Net.buzz(p, 2, 0.3f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- magma

    /** A row of geysers from you to where you aim. */
    static final class Eruption extends Tap {
        Eruption() { super("eruption", 110); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 from = p.position(), to = Ray.cast(p, aim, 22, 0.8).at(), flat = ShieldBlock.flat(to.subtract(from));
            double far = Math.max(4, new Vec3(to.x - from.x, 0, to.z - from.z).length());
            int steps = (int) Math.clamp(far / 2, 2, 11);
            Later.repeat(p, 2, n -> {
                Vec3 at = ground(p, from.add(flat.scale((n + 1) * far / steps)).add(0, (to.y - from.y) * (n + 1) / steps, 0));
                boolean last = n + 1 >= steps;
                if (at != null) {
                    double r = last ? 3 : 1.7;
                    for (LivingEntity e : Fx.living(p, at.add(0, 0.8, 0), r)) { Shock.hurt(p, e, last ? 10 : 6); e.igniteForSeconds(5); Shock.shove(e, new Vec3(0, last ? 0.9 : 0.55, 0)); }
                    for (int i = 0; i < (last ? 40 : 14); i++) { Vec3 j = Fx.jitter(p.getRandom(), 0.09); Fx.fly(p, i % 4 == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, at.add(j.x * 4, 0.1, j.z * 4), new Vec3(j.x, 0.25 + p.getRandom().nextDouble() * (last ? 0.6 : 0.35), j.z)); }
                    Fx.puff(p, ParticleTypes.LAVA, at, last ? 24 : 7, 0.3, 0);
                    Fx.sound(p, at, last ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.FIRECHARGE_USE, 0.8f, last ? 0.8f : 0.6f);
                }
                return !last;
            });
            Fx.sound(p, SoundEvents.LAVA_AMBIENT, 1.5f, 0.6f);
        }
    }

    static final class HeatWave extends Tap {
        HeatWave() { super("heat_wave", 130); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position();
            Shock.ring(p, c, 7, 8, 0.4);
            for (LivingEntity e : Fx.living(p, c, 7)) e.igniteForSeconds(7);
            for (int i = 0; i < 72; i++) { double a = i * Math.PI / 36; Fx.fly(p, i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, c.add(Math.cos(a), 0.3, Math.sin(a)), new Vec3(Math.cos(a) * 0.45, 0.04, Math.sin(a) * 0.45)); }
            ring(p, c.add(0, 0.2, 0), 0xFF8A2A, 7);
            Fx.sound(p, SoundEvents.BLAZE_SHOOT, 1f, 0.5f);
            Net.buzz(p, 2, 0.3f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- storm

    static final class SkyStrike extends Tap {
        SkyStrike() { super("sky_strike", 80); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 48, 0.9).at();
            int color = glow(p, 0x8CC8FF);
            ring(p, at.add(0, 0.1, 0), color, 3.5);
            Later.repeat(p, 1, n -> {
                if (n < 5) return true;
                for (int i = 0; i < 3; i++) Fx.zigzag(p, at.add(Fx.jitter(p.getRandom(), 1.5)).add(0, 22, 0), at, i == 0 ? 0xFFFFFF : color);
                for (LivingEntity e : Fx.living(p, at, 3.6)) { Shock.hurt(p, e, 14); Shock.shove(e, ShieldBlock.flat(e.position().subtract(at)).scale(0.5).add(0, 0.5, 0)); effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 40, 4); }
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at, 40, 0.8, 0.5);
                Fx.sound(p, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 2f, 1.2f);
                Fx.sound(p, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1f, 1f);
                return false;
            });
        }
    }

    static final class BoltRide extends Tap {
        BoltRide() { super("bolt_ride", 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            int color = glow(p, 0x8CC8FF);
            Vec3 a = p.position().add(0, p.getBbHeight() * 0.55, 0);
            blink(p, 20);
            Vec3 now = p.position().add(0, p.getBbHeight() * 0.55, 0), b = now.distanceTo(a) < 1 ? a.add(p.getLookAngle().scale(5)) : now; // no room: only the lightning goes
            for (int i = 0; i < 3; i++) Fx.zigzag(p, a, b, i == 0 ? 0xFFFFFF : color);
            for (LivingEntity e : between(p, a, b, 1.2)) { Shock.hurt(p, e, 8); Fx.zigzag(p, b, middle(e), color); }
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, b, 24, 0.4, 0.3);
            Fx.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.8f);
            Net.buzz(p, 2, 0.2f, 0.9f);
        }
    }

    // ---------------------------------------------------------------- crystal

    static final class CrystalSpikes extends Tap {
        CrystalSpikes() { super("crystal_spikes", 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 from = p.position(), d = ShieldBlock.flat(p.getLookAngle()), r = d.cross(UP);
            int color = glow(p, 0xF4C8FF);
            java.util.Set<Integer> hit = new java.util.HashSet<>();
            Later.repeat(p, 1, n -> {
                double far = 1.8 + n * 1.2, wide = 0.3 + n * 0.12;
                for (int s = -1; s <= 1; s++) {
                    Vec3 at = ground(p, from.add(d.scale(far)).add(r.scale(s * wide * 1.4)));
                    if (at == null) continue;
                    spike(p, at, UP.add(d.scale(0.45)).add(r.scale(s * 0.35)).add(Fx.jitter(p.getRandom(), 0.12)), color, 0.9 + n * 0.12 + (s == 0 ? 0.5 : 0));
                    for (LivingEntity e : Fx.living(p, at.add(0, 0.7, 0), 1.3)) if (hit.add(e.getId())) { Shock.hurt(p, e, 9); Shock.shove(e, d.scale(0.3).add(0, 0.6, 0)); }
                }
                Fx.sound(p, from.add(d.scale(far)), SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 0.7f + n * 0.08f);
                return n < 9;
            });
            Net.buzz(p, 2, 0.3f, 0.7f);
        }
    }

    /** Can't move, and takes a hard hit when it breaks. */
    static final class CrystalPrison extends Tap {
        CrystalPrison() { super("crystal_prison", 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 26, 1);
            Vec3 at = hit.entity() != null ? hit.entity().position() : hit.at();
            var all = Fx.living(p, at.add(0, 0.8, 0), 2.6);
            int color = glow(p, 0xF4C8FF);
            for (LivingEntity e : all) {
                effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 46, 9);
                effect(p, e, MobEffects.WEAKNESS, 46, 4);
                e.setDeltaMovement(Vec3.ZERO);
                e.hurtMarked = true;
                double r = e.getBbWidth() * 0.5 + 0.25;
                for (int i = 0; i < 7; i++) { double a = i * Math.PI * 2 / 7; Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)); spike(p, e.position().add(o.scale(r)), UP.scale(2.4).add(o.scale(i % 2 == 0 ? 0.5 : -0.35)), color, e.getBbHeight() * (0.65 + 0.12 * (i % 3))); }
            }
            Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_PLACE, 1.5f, 0.6f);
            Later.repeat(p, 40, n -> {
                if (n == 0) return true;
                for (LivingEntity e : all) if (e.isAlive()) { Shock.hurt(p, e, 10); Fx.puff(p, ParticleTypes.END_ROD, middle(e), 20, 0.4, 0.15); Fx.sound(p, middle(e), SoundEvents.GLASS_BREAK, 1f, 0.8f); }
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- weaver

    /** All four legs, twice. */
    static final class LegFlurry extends Tap {
        LegFlurry() { super("leg_flurry", 60); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (Loadout.of(p).provides(Abilities.HELPER_ARMS, side) && !Loadout.of(p).isOn(Abilities.HELPER_ARMS)) PowerServer.toggle(p, Abilities.HELPER_ARMS);
            Later.repeat(p, 2, n -> {
                var all = ahead(p, p.getEyePosition(), p.getLookAngle(), 6.5, 0.4, 4);
                LivingEntity e = all.isEmpty() ? null : all.get(n % all.size());
                Vec3 at = e != null ? middle(e) : p.getEyePosition().add(p.getLookAngle().add(Fx.jitter(p.getRandom(), 0.2)).scale(3.5));
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Strike(p.getId(), n % 4, at));
                if (e != null) { Shock.hurt(p, e, 4); Shock.shove(e, p.getLookAngle().scale(0.1)); Fx.puff(p, ParticleTypes.CRIT, at, 5, 0.2, 0.2); }
                Fx.sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.5f + n * 0.05f);
                return n < 7;
            });
        }
    }

    static final class WebTrap extends Tap {
        WebTrap() { super("web_trap", 140); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.SPIDER_AMBIENT, 0.5f, 1.8f);
            PowerShot.spell(p, new ItemStack(Items.COBWEB), aim.pos(), aim.dir(), 1.8f, at -> {
                Vec3 c = at.add(0, 0.6, 0);
                var all = Fx.living(p, at, 5);
                for (int i = 0; i < 10; i++) { double a = i * Math.PI / 5; Net.beam(p, c, at.add(Math.cos(a) * 4.5, 0.05, Math.sin(a) * 4.5), 0xD0FFFFFF, 0.02f, 70); }
                for (int r = 1; r <= 3; r++) for (int i = 0; i < 10; i++) { double a = i * Math.PI / 5, b = a + Math.PI / 5, q = r / 3.3; Net.beam(p, c.lerp(at.add(Math.cos(a) * 4.5, 0.05, Math.sin(a) * 4.5), q), c.lerp(at.add(Math.cos(b) * 4.5, 0.05, Math.sin(b) * 4.5), q), 0xB0FFFFFF, 0.015f, 70); }
                for (LivingEntity e : all) { Shock.hurt(p, e, 4); effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 100, 6); if (e.getMaxHealth() < 100) { Vec3 d = at.subtract(e.position()); Shock.shove(e, new Vec3(d.x * 0.2, 0.15, d.z * 0.2)); } Net.beam(p, c, middle(e), 0xE0FFFFFF, 0.03f, 70); }
                Fx.sound(p, at, SoundEvents.WOOL_PLACE, 1.5f, 0.7f);
            });
        }
    }

    // ---------------------------------------------------------------- ronin

    static final class BladeStorm extends Tap {
        BladeStorm() { super("blade_storm", 90); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Later.repeat(p, 2, n -> {
                Vec3 look = p.getLookAngle(), r = ShieldBlock.flat(look).cross(UP);
                double a = Math.PI * (n + 0.5) / 8, s = p.getScale();
                Vec3 from = p.position().add(0, 1.3 * s, 0).add(r.scale(Math.cos(a) * 1.4 * s)).add(0, Math.sin(a) * 1.1 * s, 0);
                var all = ahead(p, p.getEyePosition(), look, 24, 0.6, 8);
                Vec3 to = all.isEmpty() ? p.getEyePosition().add(look.scale(20)) : middle(all.get(n % all.size()));
                PowerShot.fire(p, PowerShot.Kind.BLADE, new ItemStack(Items.IRON_SWORD), from, to.subtract(from).normalize(), 2.2f);
                Fx.sound(p, from, SoundEvents.TRIDENT_THROW.value(), 0.5f, 1.4f + n * 0.05f);
                return n < 7;
            });
        }
    }

    private static final Map<UUID, Long> GUARD = new HashMap<>();

    /** Hold up to two seconds: whoever hits you gets it back. */
    static final class Counter extends Ability {
        Counter() { super(HeroVR.id("counter"), Kind.HOLD, 50); }
        @Override public void start(ServerPlayer p, Side side, Aim aim) { Fx.sound(p, SoundEvents.TRIDENT_RETURN, 0.8f, 1.5f); }
        @Override public void release(ServerPlayer p, Side side, Aim aim, int ticks) { GUARD.remove(p.getUUID()); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 40) { GUARD.remove(p.getUUID()); return; }
            GUARD.put(p.getUUID(), p.level().getGameTime() + 1);
            if (ticks % 5 == 0) Fx.puff(p, ParticleTypes.END_ROD, p.position().add(p.getLookAngle().scale(0.8)).add(0, 1.2 * p.getScale(), 0), 2, 0.2, 0.01);
        }
    }

    static boolean counters(ServerPlayer p, Entity by) {
        Long until = GUARD.get(p.getUUID());
        if (until == null || p.level().getGameTime() > until || by == null || by == p) return false;
        Fx.sound(p, SoundEvents.SHIELD_BLOCK, 1f, 1.5f);
        Net.buzz(p, 2, 0.15f, 1f);
        if (by instanceof LivingEntity e && e.distanceTo(p) < 12) {
            Vec3 m = middle(e), a = p.position().add(0, 1.2, 0);
            Net.beam(p, a, m, 0xE0000000 | glow(p, 0xFFD98A), 0.05f, 6);
            for (int i = 0; i < 2; i++) { Vec3 s = Fx.jitter(p.getRandom(), 1).normalize(); Net.beam(p, m.add(s), m.subtract(s), 0xF0FFFFFF, 0.05f, 6); }
            // not in the middle of its own hit
            Later.repeat(p, 1, n -> { if (e.isAlive()) { Shock.hurt(p, e, 12); Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.8).add(0, 0.3, 0)); } return false; });
            Fx.sound(p, m, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.9f);
        }
        return true;
    }
}
