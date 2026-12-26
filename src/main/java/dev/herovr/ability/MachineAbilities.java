package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Two powers each for the second lot of machines. */
final class MachineAbilities {
    private MachineAbilities() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static int glow(ServerPlayer p) { return Fx.color(p, GearSlot.SUIT, 0xFFD27A); }
    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }
    private static void slow(ServerPlayer p, LivingEntity e, int ticks, int level) { e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), p); }
    private static void ring(ServerPlayer p, Vec3 at, Vec3 facing, double size) { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at, facing, glow(p), (float) size)); }

    /** An explosion that leaves blocks alone. */
    private static void blast(ServerPlayer p, Vec3 at, double r, float damage) {
        for (LivingEntity e : Fx.living(p, at, r)) { Shock.hurt(p, e, damage); Shock.shove(e, middle(e).subtract(at).normalize().scale(0.8).add(0, 0.4, 0)); }
        Fx.puff(p, ParticleTypes.EXPLOSION, at, 3, r * 0.2, 0);
        Fx.puff(p, ParticleTypes.FLAME, at, 14, 0.3, 0.1);
        Fx.puff(p, ParticleTypes.LARGE_SMOKE, at, 8, 0.4, 0.03);
        Fx.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.1f);
    }

    /** One of the guns over your shoulders. */
    private static Vec3 gun(ServerPlayer p, int side) {
        double s = p.getScale();
        return p.position().add(Vec3.directionFromRotation(0, p.yBodyRot + 90).scale(side * 0.55 * s)).add(Vec3.directionFromRotation(0, p.yBodyRot).scale(0.55 * s)).add(0, 1.78 * s, 0);
    }

    // ---------------------------------------------------------------- arsenal

    /** Two of them. They overheat after five seconds. */
    static final class Minigun extends Ability {
        static final int HOT = 100;
        Minigun() { super(HeroVR.id("minigun"), Kind.HOLD, 30); }
        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks < 5) { if (ticks == 1) Fx.sound(p, SoundEvents.MINECART_RIDING, 0.4f, 1.8f); return; }
            if (ticks == HOT) { Fx.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.8f, 0.8f); for (int i = -1; i <= 1; i += 2) Fx.puff(p, ParticleTypes.LARGE_SMOKE, gun(p, i), 6, 0.1, 0.02); }
            if (ticks >= HOT) return;
            Aim a = PowerServer.aim(p, side);
            int g = ticks % 2 == 0 ? 1 : -1;
            Ray hit = Ray.cast(p, new Aim(a.pos(), a.dir().add(Fx.jitter(p.getRandom(), 0.018)).normalize()), 48, 0.35);
            Vec3 from = gun(p, g);
            Net.beam(p, from, hit.at(), 0xC0000000 | glow(p), 0.018f, 2);
            Fx.puff(p, ParticleTypes.CRIT, hit.at(), 1, 0.05, 0.1);
            if (hit.entity() instanceof LivingEntity e) Shock.hurt(p, e, 1.5f);
            if (ticks % 2 == 0) { Fx.sound(p, from, SoundEvents.FIREWORK_ROCKET_BLAST, 0.35f, 1.5f + p.getRandom().nextFloat() * 0.2f); Net.buzz(p, 2, 0.05f, 0.35f); }
            if (ticks % 3 == 0) Fx.puff(p, ParticleTypes.SMOKE, from, 1, 0.03, 0.01);
        }
    }

    static final class Barrage extends Ability {
        Barrage() { super(HeroVR.id("barrage"), Kind.TAP, 140); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 goal = Ray.cast(p, aim, 48, 1).at();
            List<LivingEntity> all = new ArrayList<>(Fx.living(p, goal, 12));
            all.removeIf(e -> !p.hasLineOfSight(e));
            all.sort(Comparator.comparingDouble(e -> middle(e).distanceToSqr(goal)));
            Later.repeat(p, 2, n -> {
                Vec3 from = gun(p, n % 2 == 0 ? 1 : -1);
                PowerShot.missile(p, from, UP.add(aim.dir().scale(0.6)).add(Fx.jitter(p.getRandom(), 0.25)).normalize(), all.isEmpty() ? null : all.get(n % all.size()), goal.add(Fx.jitter(p.getRandom(), 1)));
                Fx.puff(p, ParticleTypes.CLOUD, from, 4, 0.1, 0.05);
                Fx.sound(p, from, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.9f, 0.9f + n * 0.04f);
                Net.buzz(p, 2, 0.08f, 0.6f);
                return n < 7;
            });
        }
    }

    // ---------------------------------------------------------------- skyhawk

    /** A row of bombs through the spot you point at. */
    static final class Airstrike extends Ability {
        Airstrike() { super(HeroVR.id("airstrike"), Kind.TAP, 180); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 64, 1).at(), along = ShieldBlock.flat(aim.dir());
            ring(p, at.add(0, 0.2, 0), UP, 4);
            Fx.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.8f, 1.6f);
            Later.repeat(p, 3, n -> {
                if (n < 4) { if (n == 1) Fx.sound(p, at, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.5f, 0.6f); return true; }
                Vec3 spot = at.add(along.scale((n - 7) * 2.2)).add(0, 0.5, 0);
                Vec3 top = p.level().clip(new ClipContext(spot, spot.add(0, 20, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().subtract(0, 0.6, 0);
                PowerShot.spell(p, new ItemStack(Items.FIRE_CHARGE), top, new Vec3(along.x * 0.12, -1, along.z * 0.12).normalize(), 1.7f, hit -> blast(p, hit, 3, 9));
                return n < 10;
            });
        }
    }

    /** The push is in client/Moves. Whoever you fly past gets the bang. */
    static final class SonicDash extends Ability {
        SonicDash() { super(HeroVR.id("sonic_dash"), Kind.TAP, 45); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 120);
            Vec3 d = p.getLookAngle();
            for (int i = 0; i < 3; i++) ring(p, p.position().add(0, 1, 0).add(d.scale(i * 1.4)), d, 2.6 - i * 0.6);
            Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.7f, 1.7f);
            Net.buzz(p, 2, 0.25f, 0.95f);
            Set<Integer> hit = new HashSet<>();
            Later.repeat(p, 1, n -> {
                for (LivingEntity e : Fx.living(p, p.position().add(0, 1, 0), 3)) if (hit.add(e.getId())) { Shock.hurt(p, e, 9); Shock.shove(e, middle(e).subtract(p.position()).normalize().scale(0.9).add(0, 0.35, 0)); }
                Fx.puff(p, ParticleTypes.CLOUD, p.position().add(0, 0.8, 0), 3, 0.2, 0.02);
                return n < 10;
            });
        }
    }

    // ---------------------------------------------------------------- leviathan

    static final class Harpoon extends Ability {
        Harpoon() { super(HeroVR.id("harpoon"), Kind.TAP, 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 34, 0.7);
            Net.beam(p, aim.pos(), hit.at(), 0xFF8A9098, 0.03f, 12);
            Fx.sound(p, SoundEvents.CROSSBOW_SHOOT, 1f, 0.6f);
            Fx.sound(p, hit.at(), SoundEvents.TRIDENT_HIT, 1f, 0.8f);
            Net.buzz(p, side.ordinal(), 0.15f, 0.9f);
            if (!(hit.entity() instanceof LivingEntity e)) return;
            Shock.hurt(p, e, 11);
            if (e.getMaxHealth() >= 100) return;
            Later.repeat(p, 2, n -> { // reeled in
                if (!e.isAlive() || n > 9) return false;
                Vec3 to = p.position().add(ShieldBlock.flat(p.getLookAngle()).scale(2 * p.getScale())).subtract(e.position());
                if (to.length() < 1.2) return false;
                Shock.shove(e, to.normalize().scale(Math.min(1.1, 0.35 + to.length() * 0.1)).add(0, 0.12, 0));
                slow(p, e, 20, 3);
                Net.beam(p, p.getEyePosition().add(0, -0.4, 0), middle(e), 0xFF8A9098, 0.03f, 3);
                Fx.sound(p, SoundEvents.CHAIN_STEP, 0.6f, 1.4f);
                return true;
            });
        }
    }

    /** Sucks everyone in, then goes off. */
    static final class DepthCharge extends Ability {
        DepthCharge() { super(HeroVR.id("depth_charge"), Kind.TAP, 150); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.DISPENSER_LAUNCH, 1f, 0.6f);
            PowerShot.spell(p, new ItemStack(Items.BARREL), aim.pos(), aim.dir(), 1.5f, hit -> {
                Vec3 at = hit.add(0, 0.4, 0);
                Later.repeat(p, 1, n -> {
                    if (n < 24) {
                        for (LivingEntity e : Fx.living(p, at, 7)) if (e.getMaxHealth() < 100) { Vec3 to = at.subtract(middle(e)); e.setDeltaMovement(e.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.14))); e.hurtMarked = true; }
                        for (int i = 0; i < 6; i++) { double a = n * 0.5 + i * Math.PI / 3, r = 5 * (1 - n / 26.0); Fx.puff(p, ParticleTypes.SPLASH, at.add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 3, 0.1, 0); }
                        if (n % 6 == 0) Fx.sound(p, at, SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 0.8f + n * 0.04f);
                        return true;
                    }
                    blast(p, at, 5, 13);
                    Fx.puff(p, ParticleTypes.SPLASH, at, 120, 1.6, 0.4);
                    Fx.puff(p, ParticleTypes.BUBBLE_POP, at, 40, 1.2, 0.2);
                    Fx.sound(p, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5f, 0.6f);
                    ring(p, at, UP, 5.5);
                    return false;
                });
            });
        }
    }

    // ---------------------------------------------------------------- excavator

    /** Three by three, straight ahead (or up, or down). The same rules as the drill: only where you may dig. */
    static final class TunnelBore extends Ability {
        TunnelBore() { super(HeroVR.id("tunnel_bore"), Kind.HOLD, 10); }
        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks % 3 == 0) { Fx.sound(p, SoundEvents.GRINDSTONE_USE, 0.6f, 0.7f); Net.buzz(p, 2, 0.12f, 0.6f); }
            Aim a = PowerServer.aim(p, side);
            if (ticks % 5 == 0) for (LivingEntity e : Fx.living(p, a.pos().add(a.dir().scale(2)), 2)) { Shock.hurt(p, e, 5); Shock.shove(e, a.dir().scale(0.2)); }
            if (ticks % 6 != 5) return;
            BlockHitResult hit = p.level().clip(new ClipContext(a.pos(), a.pos().add(a.dir().scale(6)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            if (hit.getType() == HitResult.Type.MISS) return;
            Direction.Axis axis = Direction.getNearest(a.dir().x, a.dir().y, a.dir().z).getAxis();
            BlockPos c = hit.getBlockPos();
            // standing in a tunnel you want its floor level with your feet
            if (axis != Direction.Axis.Y && Math.abs(a.dir().y) < 0.5) c = new BlockPos(c.getX(), Math.max(c.getY(), p.blockPosition().getY() + 1), c.getZ());
            int n = 0;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                BlockPos b = switch (axis) { case X -> c.offset(0, i, j); case Y -> c.offset(i, 0, j); case Z -> c.offset(i, j, 0); };
                float hard = p.level().getBlockState(b).getDestroySpeed(p.level(), b);
                if (hard >= 0 && hard < 25 && TechAbilities.dig(p, b)) n++; // not through obsidian
            }
            if (n > 0) Fx.sound(p, hit.getLocation(), SoundEvents.DEEPSLATE_BREAK, 1f, 0.6f);
        }
    }

    /** Rock teeth all around you. */
    static final class RockBreaker extends Ability {
        RockBreaker() { super(HeroVR.id("rock_breaker"), Kind.TAP, 130); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position();
            Set<Integer> hit = new HashSet<>();
            Fx.sound(p, SoundEvents.PISTON_EXTEND, 1f, 0.5f);
            Later.repeat(p, 2, n -> {
                double r = 2 + n * 1.7;
                int all = 7 + n * 4;
                for (int i = 0; i < all; i++) {
                    double a = i * Math.PI * 2 / all + n * 0.4;
                    Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a)), over = c.add(o.scale(r)).add(0, 1.4, 0);
                    var floor = p.level().clip(new ClipContext(over, over.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                    if (floor.getType() == HitResult.Type.MISS) continue;
                    int rock = p.level().getBlockState(floor.getBlockPos()).getMapColor(p.level(), floor.getBlockPos()).col;
                    Net.show(p, new Net.Show(Net.Show.SPIKE, p.getId(), floor.getLocation(), UP.add(o.scale(0.7)), rock == 0 ? 0x808080 : rock, (float) (0.9 + n * 0.25 + p.getRandom().nextDouble() * 0.5)));
                }
                for (LivingEntity e : Fx.living(p, c.add(0, 0.8, 0), r + 1)) if (hit.add(e.getId())) { Shock.hurt(p, e, 11); Shock.shove(e, ShieldBlock.flat(e.position().subtract(c)).scale(0.6).add(0, 0.75, 0)); }
                Fx.sound(p, SoundEvents.DEEPSLATE_BREAK, 1.5f, 0.5f);
                Fx.sound(p, SoundEvents.MACE_SMASH_GROUND, 0.8f, 0.6f);
                Net.buzz(p, 2, 0.15f, 1f);
                return n < 3;
            });
        }
    }

    // ---------------------------------------------------------------- railgun

    /** Charge it (a second and a half for all of it), let go. Goes through everyone up to the first wall. */
    static final class Railgun extends Ability {
        static final int FULL = 30;
        Railgun() { super(HeroVR.id("railgun"), Kind.HOLD, 30); }
        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Vec3 at = Fx.nozzle(p, PowerServer.aim(p, side));
            if (ticks <= FULL && ticks % 3 == 0) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 0.8f, 0.6f + 1.4f * ticks / FULL);
            if (ticks == FULL) { Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 2f); Net.buzz(p, side.ordinal(), 0.2f, 0.6f); }
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at, ticks >= FULL ? 3 : 1, 0.07, 0.03);
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            float charge = Math.min(1, ticks / (float) FULL);
            Vec3 far = p.level().clip(new ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(72 * dev.herovr.gear.Upgrades.range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            for (LivingEntity e : Fx.living(p, aim.pos().lerp(far, 0.5), aim.pos().distanceTo(far) / 2 + 2)) {
                if (e.getBoundingBox().inflate(0.45).clip(aim.pos(), far).isEmpty()) continue;
                Shock.hurt(p, e, 5 + 19 * charge);
                Shock.shove(e, aim.dir().scale(1.6 * charge).add(0, 0.2, 0));
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, middle(e), 14, 0.3, 0.4);
            }
            int color = glow(p);
            Vec3 from = Fx.nozzle(p, aim);
            Net.beam(p, from, far, 0x80000000 | color, 0.05f + 0.09f * charge, 9);
            Net.beam(p, from, far, 0xF0FFFFFF, 0.015f + 0.03f * charge, 6);
            for (int i = 1; i <= 5 * charge; i++) ring(p, aim.pos().add(aim.dir().scale(i * 2.2)), aim.dir(), 0.5 + 0.1 * i);
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, far, 20, 0.2, 0.4);
            Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.4f + 0.6f * charge, 1.9f);
            Fx.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.5f * charge, 1.8f);
            Net.buzz(p, 2, 0.25f, 0.4f + 0.6f * charge);
        }
    }

    /** Up they go, and down again hard. Shots stop, and things lying around come to you. */
    static final class MagnetStorm extends Ability {
        MagnetStorm() { super(HeroVR.id("magnet_storm"), Kind.TAP, 170); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position();
            var all = Fx.living(p, c.add(0, 1, 0), 11);
            all.removeIf(e -> e.getMaxHealth() >= 100);
            int color = glow(p);
            for (ItemEntity i : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(14))) { i.setDeltaMovement(c.add(0, 1, 0).subtract(i.position()).scale(0.14).add(0, 0.2, 0)); i.hurtMarked = true; }
            Later.repeat(p, 1, n -> {
                if (n < 26) {
                    for (LivingEntity e : all) if (e.isAlive()) { double up = c.y + 4.2 - e.getY(); e.setDeltaMovement(0, Math.clamp(up * 0.18, -0.2, 0.55), 0); e.hurtMarked = true; e.fallDistance = 0; }
                    for (Entity e : Shock.near(p, c, 11)) if (e instanceof Projectile s && s.getOwner() != p) { s.setDeltaMovement(Vec3.ZERO); s.hurtMarked = true; }
                    if (n % 5 == 0) for (LivingEntity e : all) if (e.isAlive()) Fx.zigzag(p, c.add(0, 1.4, 0), middle(e), color);
                    if (n % 4 == 0) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 1f, 0.7f + n * 0.04f);
                    return true;
                }
                if (n == 26) { for (LivingEntity e : all) { e.setDeltaMovement(0, -2.4, 0); e.hurtMarked = true; } Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 1f, 1.4f); return true; }
                if (n < 29) return true;
                for (LivingEntity e : all) if (e.isAlive()) { Shock.hurt(p, e, 13); slow(p, e, 40, 3); Fx.puff(p, ParticleTypes.CLOUD, e.position(), 8, 0.3, 0.06); }
                if (!all.isEmpty()) { Fx.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.8f); Net.buzz(p, 2, 0.3f, 1f); }
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- clockwork

    static final class SteamBurst extends Ability {
        SteamBurst() { super(HeroVR.id("steam_burst"), Kind.HOLD, 20); }
        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 80) return;
            Aim a = PowerServer.aim(p, side);
            Vec3 from = Fx.nozzle(p, a);
            for (int i = 0; i < 4; i++) Fx.fly(p, i == 0 ? ParticleTypes.POOF : ParticleTypes.CLOUD, from, a.dir().add(Fx.jitter(p.getRandom(), 0.12)).scale(0.65));
            if (ticks % 4 == 0) {
                Fx.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.4f, 0.7f + p.getRandom().nextFloat() * 0.2f);
                Net.buzz(p, side.ordinal(), 0.08f, 0.4f);
                for (LivingEntity e : Fx.living(p, a.pos(), 8)) {
                    Vec3 to = middle(e).subtract(a.pos());
                    if (to.length() > 1.5 && to.normalize().dot(a.dir()) < 0.82) continue;
                    Shock.hurt(p, e, 3);
                    Shock.shove(e, a.dir().scale(0.35).add(0, 0.08, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, dev.herovr.gear.Upgrades.last(40), 0, false, false, true), p);
                }
            }
        }
    }

    /** Four seconds in which only you move. */
    static final class StopClock extends Ability {
        StopClock() { super(HeroVR.id("stop_clock"), Kind.TAP, 400); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position();
            Fx.sound(p, SoundEvents.BELL_BLOCK, 1.5f, 0.5f);
            for (int i = 1; i <= 3; i++) ring(p, c.add(0, 0.2 + i * 0.5, 0), UP, 11 - i);
            record Held(Entity e, Vec3 at, Vec3 v) {}
            List<Held> all = new ArrayList<>();
            for (Entity e : Shock.near(p, c.add(0, 1, 0), 10)) if (e instanceof LivingEntity l && l.getMaxHealth() < 200 || e instanceof Projectile s && s.getOwner() != p) all.add(new Held(e, e.position(), e.getDeltaMovement()));
            Later.repeat(p, 1, n -> {
                boolean over = n >= 80;
                for (Held h : all) {
                    if (h.e.isRemoved()) continue;
                    if (over) { if (h.e instanceof Projectile) { h.e.setDeltaMovement(h.v.scale(-1)); h.e.hurtMarked = true; } continue; } // shots go back
                    h.e.setDeltaMovement(Vec3.ZERO);
                    h.e.hurtMarked = true;
                    h.e.fallDistance = 0;
                    if (h.e instanceof ServerPlayer) { if (n % 10 == 0) slow(p, (LivingEntity) h.e, 15, 9); continue; }
                    h.e.setPos(h.at);
                    if (h.e instanceof LivingEntity l && n % 10 == 0) { slow(p, l, 15, 9); l.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dev.herovr.gear.Upgrades.last(15), 9, false, false, true), p); }
                    if (h.e instanceof Mob m) m.getNavigation().stop();
                }
                if (n % 10 == 0 && !over) Fx.sound(p, SoundEvents.NOTE_BLOCK_HAT.value(), 1f, n % 20 == 0 ? 0.9f : 0.7f);
                if (over) Fx.sound(p, SoundEvents.BELL_BLOCK, 0.8f, 1.2f);
                return !over;
            });
        }
    }
}
