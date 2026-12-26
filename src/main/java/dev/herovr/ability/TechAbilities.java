package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Gadgets with electronics in them. The holograms themselves are only on your own screen: client/holo. */
public final class TechAbilities {
    private TechAbilities() {}

    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }
    private static void effect(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what, int ticks, int level, ServerPlayer by) { e.addEffect(new MobEffectInstance(what, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), by); }
    private static void ring(ServerPlayer p, Vec3 at, Vec3 facing, int color, double size) { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at, facing, color, (float) size)); }
    private static final Vec3 UP = new Vec3(0, 1, 0);

    /** You, players around you and your pets. */
    private static List<LivingEntity> friends(ServerPlayer p, Vec3 at, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), e -> e.isAlive() && e.position().distanceTo(at) <= r && (e instanceof Player || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())));
    }

    /** A screen that goes on and off. */
    static final class Screen extends Ability {
        Screen(String name) { super(HeroVR.id(name), Kind.TOGGLE, 0); }
        @Override public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.5f, on ? 1.8f : 1.2f); Fx.sound(p, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 0.25f, 2f); }
    }

    /** The mark is kept by your own game (client/holo/Waypoints). */
    static final class Waypoint extends Ability {
        Waypoint() { super(HeroVR.id("waypoint"), Kind.TAP, 6); }
        @Override public void start(ServerPlayer p, Side side, Aim aim) { Fx.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 2f); }
    }

    // ---------------------------------------------------------------- drone

    /** Where a drone hovers. The same on both sides. */
    public static Vec3 drone(Vec3 feet, float yaw, double time) {
        return feet.add(Vec3.directionFromRotation(0, yaw + 90).scale(1.2 + 0.08 * Math.sin(time * 0.07))).add(Vec3.directionFromRotation(0, yaw).scale(1.5 + 0.12 * Math.cos(time * 0.05))).add(0, 2.3 + 0.1 * Math.sin(time * 0.11), 0);
    }

    /** Marks enemies for everyone, stings the nearest and brings you what's lying around. */
    static final class Drone extends Ability {
        Drone() { super(HeroVR.id("drone"), Kind.TOGGLE, 0); }

        @Override public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, on ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, 0.5f, 1.9f); Fx.sound(p, SoundEvents.BEE_LOOP, on ? 0.7f : 0.3f, 1.6f); }

        @Override
        public void onTick(ServerPlayer p) {
            Vec3 at = drone(p.position(), p.yBodyRot, p.tickCount);
            if (p.tickCount % 50 == 0) Fx.sound(p, at, SoundEvents.BEE_LOOP, 0.15f, 1.8f);
            if (p.tickCount % 2 == 0) for (ItemEntity i : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(7))) {
                if (i.hasPickUpDelay() || i.getOwner() == p && i.getAge() < 60) continue; // not what you just threw away
                Vec3 to = p.position().add(0, 0.5, 0).subtract(i.position());
                i.setDeltaMovement(to.normalize().scale(0.3).add(0, 0.06, 0));
                i.hurtMarked = true;
            }
            if (p.tickCount % 24 != 0) return;
            LivingEntity best = null;
            for (LivingEntity e : Fx.living(p, p.position(), 24)) {
                if (!BackAbilities.foe(p, e) || Shadowed.of(e) != null) continue;
                effect(e, MobEffects.GLOWING, 40, 0, p);
                if (e.distanceTo(p) < 16 && p.hasLineOfSight(e) && (best == null || e.distanceTo(p) < best.distanceTo(p))) best = e;
            }
            if (best == null) return;
            Net.beam(p, at, middle(best), 0xE0000000 | Fx.color(p, GearSlot.BACK, 0x5AD8FF), 0.02f, 4);
            Shock.hurt(p, best, 2.5f);
            Fx.sound(p, at, SoundEvents.FIREWORK_ROCKET_BLAST, 0.25f, 2f);
        }
    }

    /** It flies over there, goes off and comes back. */
    static final class DroneStrike extends Ability {
        DroneStrike() { super(HeroVR.id("drone_strike"), Kind.TAP, 110); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!dev.herovr.gear.Loadout.of(p).isOn(Abilities.DRONE)) PowerServer.toggle(p, Abilities.DRONE);
            Ray hit = Ray.cast(p, aim, 40, 0.9);
            Net.show(p, new Net.Show(Net.Show.DRONE, p.getId(), hit.at(), Vec3.ZERO, 0, 20));
            Fx.sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 1f, 1.7f);
            Later.repeat(p, 1, n -> {
                if (n < 8) return true;
                Vec3 at = hit.entity() != null && hit.entity().isAlive() ? middle(hit.entity()) : hit.at();
                for (LivingEntity e : Fx.living(p, at, 3)) { Shock.hurt(p, e, 9); Shock.shove(e, middle(e).subtract(at).normalize().scale(0.8).add(0, 0.35, 0)); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 3, p); }
                int color = Fx.color(p, GearSlot.BACK, 0x5AD8FF);
                ring(p, at, UP, color, 3.5);
                for (int i = 0; i < 5; i++) Fx.zigzag(p, at, at.add(Fx.jitter(p.getRandom(), 1).normalize().scale(2.4)), color);
                Fx.sound(p, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.7f);
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- drill gauntlet

    private record Hole(BlockPos at, float done) {}
    private static final Map<UUID, Hole> HOLES = new HashMap<>();

    /** Takes a block out as if you'd mined it with a diamond pickaxe. False where you may not, or it's too hard. */
    static boolean dig(ServerPlayer p, BlockPos at) {
        BlockState s = p.level().getBlockState(at);
        float hard = s.getDestroySpeed(p.level(), at);
        if (s.isAir() || hard < 0 || !p.mayBuild() || !p.level().mayInteract(p, at) || CommonHooks.fireBlockBreak(p.level(), p.gameMode.getGameModeForPlayer(), p, at, s).isCanceled()) return false;
        if (!p.isCreative()) Block.dropResources(s, p.level(), at, p.level().getBlockEntity(at), p, new ItemStack(Items.DIAMOND_PICKAXE));
        return p.level().destroyBlock(at, false, p);
    }

    /** Goes through a block like a diamond pickaxe would, just quicker. Only where you may dig. */
    static final class Drill extends Ability {
        Drill() { super(HeroVR.id("drill"), Kind.HOLD, 0); }

        private static void stop(ServerPlayer p) {
            Hole h = HOLES.remove(p.getUUID());
            if (h != null) p.level().destroyBlockProgress(-p.getId() - 7, h.at, -1);
        }

        @Override public void release(ServerPlayer p, Side side, Aim aim, int ticks) { stop(p); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim aim = PowerServer.aim(p, side);
            if (ticks % 3 == 0) { Fx.sound(p, SoundEvents.GRINDSTONE_USE, 0.35f, 1.7f); Net.buzz(p, side.ordinal(), 0.12f, 0.6f); }
            if (Ray.cast(p, aim, 3, 0.4).entity() instanceof LivingEntity e) {
                stop(p);
                if (ticks % 5 == 0) { Shock.hurt(p, e, 4); Fx.puff(p, ParticleTypes.CRIT, middle(e), 6, 0.2, 0.3); }
                return;
            }
            BlockHitResult hit = p.level().clip(new ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(5.5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            BlockPos at = hit.getBlockPos();
            BlockState s = p.level().getBlockState(at);
            float hard = s.getDestroySpeed(p.level(), at);
            if (hit.getType() == HitResult.Type.MISS || s.isAir() || hard < 0 || !p.mayBuild() || !p.level().mayInteract(p, at)) { stop(p); return; }
            Hole h = HOLES.get(p.getUUID());
            if (h == null || !h.at.equals(at)) { stop(p); h = new Hole(at.immutable(), 0); }
            float done = h.done + dev.herovr.gear.Upgrades.power() / (1.5f + hard * 3.2f);
            Fx.puff(p, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, s), hit.getLocation(), 4, 0.12, 0.1);
            if (done < 1) {
                HOLES.put(p.getUUID(), new Hole(h.at, done));
                p.level().destroyBlockProgress(-p.getId() - 7, h.at, (int) (done * 10));
                return;
            }
            stop(p);
            dig(p, at);
            if (!dev.herovr.gear.Upgrades.now() || p.isShiftKeyDown()) return;
            // a wide bit: everything round it that isn't any harder
            var axis = hit.getDirection().getAxis();
            for (BlockPos o : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (o.equals(at) || o.get(axis) != at.get(axis)) continue;
                BlockState t = p.level().getBlockState(o);
                float h2 = t.getDestroySpeed(p.level(), o);
                if (t.isAir() || !t.getFluidState().isEmpty() || t.hasBlockEntity() || h2 < 0 || h2 > hard + 0.5f || !p.level().mayInteract(p, o)) continue;
                dig(p, o.immutable());
            }
        }
    }

    /** Ores nearby light up through the rock, for you only. */
    static final class OreScan extends Ability {
        OreScan() { super(HeroVR.id("ore_scan"), Kind.TAP, 120); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            List<BlockPos> found = ores(p, (int) (11 * dev.herovr.gear.Upgrades.wide()));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Net.Scan(found));
            ring(p, p.position().add(0, 0.2, 0), UP, Fx.color(p, side, 0xFFC24A), 11);
            Fx.sound(p, SoundEvents.CONDUIT_ACTIVATE, 0.8f, 1.8f);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.herovr.ores", found.size()), true);
        }
    }

    /** The nearest ones, 64 at most. */
    public static List<BlockPos> ores(ServerPlayer p, int r) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos c = p.blockPosition();
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) if (p.level().getBlockState(b).is(Tags.Blocks.ORES)) out.add(b.immutable());
        out.sort(Comparator.comparingDouble(b -> b.distSqr(c)));
        return out.size() > 64 ? new ArrayList<>(out.subList(0, 64)) : out;
    }

    // ---------------------------------------------------------------- sonic cannon

    static final class SonicWave extends Ability {
        SonicWave() { super(HeroVR.id("sonic_wave"), Kind.HOLD, 4); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks % 5 != 1) return;
            Aim a = PowerServer.aim(p, side);
            int color = Fx.color(p, side, 0xFF5AC8), step = ticks / 5 % 4;
            for (int i = 0; i < 2; i++) ring(p, a.pos().add(a.dir().scale(1.6 + i * 2.6)), a.dir(), color, 0.7 + i * 0.9);
            Shock.cone(p, a.pos(), a.dir(), 11, 2.5f, 0.7);
            Symbiotes.noise(p, a.pos().add(a.dir().scale(5)), 5);
            for (Entity e : Shock.near(p, a.pos(), 6)) if (e instanceof Projectile pr && pr.getOwner() != p) { pr.setDeltaMovement(a.dir().scale(0.8)); pr.hurtMarked = true; }
            Fx.sound(p, SoundEvents.NOTE_BLOCK_BASS.value(), 1.5f, new float[]{0.7f, 0.84f, 0.94f, 0.84f}[step]);
            Fx.sound(p, SoundEvents.NOTE_BLOCK_SNARE.value(), 0.6f, 0.8f);
            Net.buzz(p, side.ordinal(), 0.1f, 0.6f);
        }
    }

    /** Wait for it. */
    static final class BassDrop extends Ability {
        BassDrop() { super(HeroVR.id("bass_drop"), Kind.TAP, 150); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            int color = Fx.color(p, side, 0xFF5AC8);
            Later.repeat(p, 2, n -> {
                if (n < 7) { Fx.sound(p, SoundEvents.NOTE_BLOCK_SNARE.value(), 0.7f, 0.8f + n * 0.17f); Net.buzz(p, 2, 0.05f, 0.1f + n * 0.08f); return true; }
                Vec3 c = p.position();
                Symbiotes.noise(p, c, 11);
                for (LivingEntity e : Fx.living(p, c, 9)) {
                    Shock.hurt(p, e, 8);
                    Shock.shove(e, ShieldBlock.flat(e.position().subtract(c)).scale(0.6).add(0, 0.75, 0));
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 50, 5, p);
                }
                for (int i = 0; i < 3; i++) ring(p, c.add(0, 0.15 + i * 0.5, 0), UP, i == 1 ? 0xFFFFFF : color, 9 - i * 2);
                for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12; Fx.puff(p, ParticleTypes.NOTE, c.add(Math.cos(a) * 3, 1, Math.sin(a) * 3), 1, 0.3, 1); }
                Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.6f);
                Fx.sound(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 3f, 0.5f);
                Net.buzz(p, 2, 0.5f, 1f);
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- gravity belt

    static final class LowGravity extends Ability {
        LowGravity() { super(HeroVR.id("low_gravity"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            Fx.modify(p, Attributes.GRAVITY, id, on ? -0.7 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            Fx.modify(p, Attributes.JUMP_STRENGTH, id, on ? 0.12 : 0, AttributeModifier.Operation.ADD_VALUE);
            PowerServer.cushion(p, 100);
            Fx.sound(p, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 0.5f, 0.7f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            Fx.modify(p, Attributes.GRAVITY, id, -0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            Fx.modify(p, Attributes.JUMP_STRENGTH, id, 0.12, AttributeModifier.Operation.ADD_VALUE);
            if (p.onGround()) return;
            PowerServer.cushion(p, 60);
            if (p.tickCount % 3 == 0) Fx.puff(p, ParticleTypes.REVERSE_PORTAL, p.position(), 1, 0.25, 0.01);
        }
    }

    static final class GravityCrush extends Ability {
        GravityCrush() { super(HeroVR.id("gravity_crush"), Kind.TAP, 130); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 30, 0.8).at();
            var dust = Fx.dust(Fx.color(p, GearSlot.BELT, 0xA06EFF), 1.3f);
            Fx.sound(p, at, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.6f);
            var all = Fx.living(p, at, 5);
            for (LivingEntity e : all) { effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 9, p); e.setDeltaMovement(0, -2.5, 0); e.hurtMarked = true; }
            Later.repeat(p, 1, n -> {
                for (int i = 0; i < 8; i++) { double a = p.getRandom().nextDouble() * Math.PI * 2, r = Math.sqrt(p.getRandom().nextDouble()) * 5; Fx.fly(p, dust, at.add(Math.cos(a) * r, 3 - n % 6 * 0.5, Math.sin(a) * r), new Vec3(0, -0.4, 0)); }
                if (n % 10 == 5) for (LivingEntity e : all) if (e.isAlive()) { Shock.hurt(p, e, 4); e.setDeltaMovement(0, -1, 0); e.hurtMarked = true; }
                if (n % 10 == 5) Fx.sound(p, at, SoundEvents.ANVIL_LAND, 0.3f, 0.5f);
                return n < 30;
            });
        }
    }

    // ---------------------------------------------------------------- arrow launcher

    static final class ArrowRain extends Ability {
        ArrowRain() { super(HeroVR.id("arrow_rain"), Kind.TAP, 150); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 48, 0.8).at();
            for (int i = 0; i < 5; i++) Net.beam(p, aim.pos(), aim.pos().add(aim.dir().add(Fx.jitter(p.getRandom(), 0.08)).add(0, 0.9, 0).normalize().scale(14)), 0xB0FFFFFF, 0.015f, 6);
            Fx.sound(p, SoundEvents.CROSSBOW_SHOOT, 1f, 0.7f);
            // from the sky, or from the ceiling
            Vec3 top = p.level().clip(new ClipContext(at.add(0, 0.5, 0), at.add(0, 16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().subtract(0, 0.6, 0);
            Later.repeat(p, 1, n -> {
                if (n < 8) return true;
                for (int i = 0; i < 2; i++) {
                    Arrow a = new Arrow(p.level(), p, new ItemStack(Items.ARROW), null);
                    a.setPos(top.x + p.getRandom().nextGaussian() * 1.5, top.y, top.z + p.getRandom().nextGaussian() * 1.5);
                    a.shoot(p.getRandom().nextGaussian() * 0.03, -1, p.getRandom().nextGaussian() * 0.03, 1.9f, 0);
                    a.setBaseDamage(2);
                    a.pickup = AbstractArrow.Pickup.DISALLOWED;
                    p.level().addFreshEntity(a);
                }
                if (n % 3 == 0) Fx.sound(p, at, SoundEvents.ARROW_SHOOT, 0.8f, 1.2f);
                return n < 24;
            });
        }
    }

    static final class BlastArrow extends Ability {
        BlastArrow() { super(HeroVR.id("blast_arrow"), Kind.TAP, 28); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerShot.spell(p, new ItemStack(Items.SPECTRAL_ARROW), aim.pos(), aim.dir(), 2.6f, at -> {
                for (LivingEntity e : Fx.living(p, at, 2.7)) { Shock.hurt(p, e, 9); Shock.shove(e, middle(e).subtract(at).normalize().scale(0.9).add(0, 0.35, 0)); }
                Fx.puff(p, ParticleTypes.EXPLOSION, at, 2, 0.3, 0);
                Fx.puff(p, ParticleTypes.FLAME, at, 14, 0.2, 0.1);
                Fx.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.4f);
                ring(p, at, UP, 0xFFB040, 2.8);
            });
            Fx.sound(p, SoundEvents.ARROW_SHOOT, 1f, 0.8f);
            Net.buzz(p, side.ordinal(), 0.15f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- hoverboard. The riding is in client/Moves.

    static final class Hoverboard extends Ability {
        Hoverboard() { super(HeroVR.id("hoverboard"), Kind.TOGGLE, 0); }

        @Override public void toggled(ServerPlayer p, boolean on) { PowerServer.cushion(p, 100); Fx.sound(p, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.8f); }

        @Override
        public void onTick(ServerPlayer p) {
            PowerServer.cushion(p, 60);
            double speed = SetPowers.speed(p);
            if (speed > 0.15 && p.tickCount % 2 == 0) for (int s = -1; s <= 1; s += 2) Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(Vec3.directionFromRotation(0, p.getYRot() + 90).scale(s * 0.2)), 1, 0.05, 0.02);
            if (p.tickCount % 12 == 0) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 0.25f + (float) Math.min(0.5, speed * 0.5), 1.4f + (float) Math.min(0.6, speed * 0.6));
        }
    }

    static final class Kickflip extends Ability {
        Kickflip() { super(HeroVR.id("kickflip"), Kind.TAP, 35); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!dev.herovr.gear.Loadout.of(p).isOn(Abilities.HOVERBOARD)) PowerServer.toggle(p, Abilities.HOVERBOARD);
            PowerServer.cushion(p, 120);
            Vec3 c = p.position().add(0, 0.5, 0);
            for (LivingEntity e : Fx.living(p, c, 3)) { Shock.hurt(p, e, 6); Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(1).add(0, 0.35, 0)); }
            Net.show(p, new Net.Show(Net.Show.FLIP, p.getId(), Vec3.ZERO, Vec3.ZERO, 0, 12));
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, c, 16, 0.5, 0.2);
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.3f);
        }
    }

    // ---------------------------------------------------------------- medic belt

    static final class HealField extends Ability {
        HealField() { super(HeroVR.id("heal_field"), Kind.TAP, 400); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = p.position().add(0, 0.1, 0);
            int color = Fx.color(p, GearSlot.BELT, 0x6BFFA0);
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.5f);
            Later.repeat(p, 1, n -> {
                if (n % 20 == 0) {
                    ring(p, at, UP, color, 4.5);
                    for (LivingEntity e : friends(p, at, 4.8)) if (e.getHealth() < e.getMaxHealth()) { e.heal(1.5f); Fx.puff(p, ParticleTypes.HEART, e.position().add(0, e.getBbHeight() + 0.2, 0), 1, 0.2, 0); }
                    Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
                }
                for (int i = 0; i < 3; i++) { double a = n * 0.13 + i * Math.PI * 2 / 3; Fx.fly(p, Fx.dust(color, 1f), at.add(Math.cos(a) * 4.4, 0.1, Math.sin(a) * 4.4), new Vec3(0, 0.1, 0)); }
                return n < 200;
            });
        }
    }

    static final class Adrenaline extends Ability {
        Adrenaline() { super(HeroVR.id("adrenaline"), Kind.TAP, 600); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (var e : List.copyOf(p.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) p.removeEffect(e.getEffect());
            p.clearFire();
            p.heal(4);
            effect(p, MobEffects.MOVEMENT_SPEED, 240, 1, p);
            effect(p, MobEffects.DAMAGE_BOOST, 240, 0, p);
            effect(p, MobEffects.ABSORPTION, 400, 2, p);
            Fx.puff(p, ParticleTypes.HAPPY_VILLAGER, p.position().add(0, 1, 0), 20, 0.4, 0.1);
            Later.repeat(p, 5, n -> { Fx.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1f, 1.6f); Net.buzz(p, 2, 0.08f, 0.6f); return n < 5; });
        }
    }

    // ---------------------------------------------------------------- holo projector

    private record Fake(Vec3 at, long until) {}
    private static final Map<UUID, Fake> FAKES = new HashMap<>();

    /** Monsters can't pick this player while they're busy with the hologram. */
    static boolean faking(LivingEntity by, ServerPlayer p) {
        Fake f = FAKES.get(p.getUUID());
        return f != null && p.level().getGameTime() < f.until && by.getMaxHealth() < 100 && by.position().distanceTo(f.at) < 20;
    }

    static final class Decoy extends Ability {
        static final int LASTS = 180;
        Decoy() { super(HeroVR.id("decoy"), Kind.TAP, 320); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 there = Ray.cast(p, aim, 9, 0.5).at().subtract(aim.dir().scale(0.4));
            Vec3 at = p.level().clip(new ClipContext(there.add(0, 0.3, 0), there.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            FAKES.put(p.getUUID(), new Fake(at, p.level().getGameTime() + LASTS));
            Net.show(p, new Net.Show(Net.Show.DECOY, p.getId(), at, new Vec3(p.getYRot(), 0, 0), Fx.color(p, GearSlot.BELT, 0x5AD8FF), LASTS));
            Fx.sound(p, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.3f);
            Later.repeat(p, 5, n -> {
                Fake f = FAKES.get(p.getUUID());
                if (f == null || f.at != at) return false;
                for (LivingEntity e : Fx.living(p, at, 18)) if (e instanceof Mob m && faking(m, p) && BackAbilities.foe(p, m)) {
                    m.setTarget(null);
                    m.getNavigation().moveTo(at.x, at.y, at.z, 1.1);
                    m.getLookControl().setLookAt(at.x, at.y + 1.5, at.z);
                    if (m.position().distanceTo(at) < 2 && n % 4 == 0) { m.swing(net.minecraft.world.InteractionHand.MAIN_HAND); Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 5, 0.3, 0.1); }
                }
                if (n * 5 < LASTS) return true;
                FAKES.remove(p.getUUID());
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 30, 0.4, 0.3);
                Fx.sound(p, at, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.8f);
                return false;
            });
        }
    }

    static final class Flashbang extends Ability {
        Flashbang() { super(HeroVR.id("flashbang"), Kind.TAP, 120); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerShot.spell(p, new ItemStack(Items.FIREWORK_STAR), aim.pos(), aim.dir(), 1.6f, at -> {
                for (LivingEntity e : Fx.living(p, at, 7)) {
                    Shock.hurt(p, e, 2);
                    effect(e, MobEffects.BLINDNESS, 100, 0, p);
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 80, 4, p);
                    effect(e, MobEffects.WEAKNESS, 100, 1, p);
                    if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
                }
                Fx.puff(p, ParticleTypes.FLASH, at, 3, 0.3, 0);
                for (int i = 0; i < 40; i++) Fx.fly(p, ParticleTypes.END_ROD, at, Fx.jitter(p.getRandom(), 1).normalize().scale(0.5));
                ring(p, at, UP, 0xFFFFFF, 7);
                Fx.sound(p, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2f, 1.8f);
            });
            Fx.sound(p, SoundEvents.SNOWBALL_THROW, 1f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- energy whip (drawn by client/Shows)

    static final class WhipCrack extends Ability {
        WhipCrack() { super(HeroVR.id("whip_crack"), Kind.TAP, 11); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 to = aim.pos().add(aim.dir().scale(7.5 * dev.herovr.gear.Upgrades.range()));
            Net.show(p, new Net.Show(Net.Show.WHIP, p.getId(), to, Vec3.ZERO, Fx.color(p, side, 0xFF6A3A), side.ordinal()));
            Later.repeat(p, 1, n -> {
                if (n < 1) return true;
                boolean any = false;
                for (LivingEntity e : Fx.living(p, aim.pos(), 1 + 7.5 * dev.herovr.gear.Upgrades.range())) if (e.getBoundingBox().inflate(0.7).clip(aim.pos(), to).isPresent() || e.getBoundingBox().inflate(0.7).contains(aim.pos())) {
                    Shock.hurt(p, e, 7);
                    Shock.shove(e, ShieldBlock.flat(aim.dir()).scale(0.4).add(0, 0.15, 0));
                    Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, middle(e), 8, 0.2, 0.2);
                    any = true;
                }
                Fx.sound(p, to, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 1.9f);
                Net.buzz(p, side.ordinal(), 0.12f, any ? 1f : 0.5f);
                return false;
            });
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.6f);
        }
    }

    static final class WhipGrab extends Ability {
        WhipGrab() { super(HeroVR.id("whip_grab"), Kind.TAP, 45); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 15, 0.9);
            Net.show(p, new Net.Show(Net.Show.WHIP, p.getId(), hit.at(), Vec3.ZERO, Fx.color(p, side, 0xFF6A3A), side.ordinal()));
            Fx.sound(p, SoundEvents.FISHING_BOBBER_THROW, 1f, 0.7f);
            if (!(hit.entity() instanceof LivingEntity e) || e.getMaxHealth() >= 100 && !(e instanceof Player)) return;
            e.stopRiding();
            Later.repeat(p, 1, n -> {
                if (n < 2) return true;
                Vec3 to = p.position().add(ShieldBlock.flat(p.getLookAngle()).scale(1.6)).subtract(e.position());
                Shock.hurt(p, e, 3);
                Shock.shove(e, new Vec3(to.x * 0.24, 0.3 + Math.max(0, to.y * 0.12), to.z * 0.24));
                effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 4, p);
                Fx.sound(p, middle(e), SoundEvents.FISHING_BOBBER_RETRIEVE, 1f, 0.7f);
                Net.buzz(p, side.ordinal(), 0.25f, 0.9f);
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- venom gauntlet

    static final class VenomSpit extends Ability {
        VenomSpit() { super(HeroVR.id("venom_spit"), Kind.TAP, 14); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            var dust = Fx.dust(Fx.color(p, side, 0x8CFF3A), 1.1f);
            PowerShot.spell(p, new ItemStack(Items.SLIME_BALL), aim.pos(), aim.dir(), 1.7f, at -> {
                for (LivingEntity e : Fx.living(p, at, 1.8)) { Shock.hurt(p, e, 4); effect(e, MobEffects.POISON, 120, 1, p); effect(e, MobEffects.WITHER, 40, 0, p); }
                Fx.puff(p, dust, at, 18, 0.4, 0);
                Fx.puff(p, ParticleTypes.ITEM_SLIME, at, 10, 0.3, 0.1);
                Fx.sound(p, at, SoundEvents.SLIME_SQUISH, 1f, 0.8f);
            });
            Fx.sound(p, SoundEvents.LLAMA_SPIT, 1f, 0.8f);
        }
    }

    static final class ToxicCloud extends Ability {
        ToxicCloud() { super(HeroVR.id("toxic_cloud"), Kind.TAP, 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 26, 0.8).at();
            var dust = Fx.dust(Fx.color(p, side, 0x8CFF3A), 2.6f);
            Fx.sound(p, at, SoundEvents.FIRE_EXTINGUISH, 1f, 0.5f);
            Later.repeat(p, 2, n -> {
                double r = Math.min(4, 1 + n * 0.3);
                for (int i = 0; i < 8; i++) { Vec3 o = Fx.jitter(p.getRandom(), 0.45); Fx.puff(p, i == 0 ? ParticleTypes.SNEEZE : dust, at.add(o.x * r, Math.abs(o.y) * 1.8, o.z * r), 1, 0.1, 0); }
                if (n % 10 == 3) for (LivingEntity e : Fx.living(p, at, r + 0.5)) { Shock.hurt(p, e, 2); effect(e, MobEffects.POISON, 80, 1, p); effect(e, MobEffects.MOVEMENT_SLOWDOWN, 40, 1, p); }
                return n < 65;
            });
        }
    }

    static void forget(ServerPlayer p) { FAKES.remove(p.getUUID()); HOLES.remove(p.getUUID()); }
}
