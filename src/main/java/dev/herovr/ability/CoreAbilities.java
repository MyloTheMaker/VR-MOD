package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.cosmic.Core;
import dev.herovr.cosmic.CoreDevice;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the seven star cores do, two powers each, and what their devices do by themselves. */
public final class CoreAbilities {
    private CoreAbilities() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    /** With the diadem on, core powers are ready again sooner. */
    private abstract static class Power extends Ability {
        Power(String id, Kind kind, int cooldown) { super(HeroVR.id(id), kind, cooldown); }
        @Override public int wait(Player p) { return Math.round(super.wait(p) * (Loadout.of(p).wears(ModContent.STAR_DIADEM.get()) ? 0.65f : 1)); }
    }
    private abstract static class Tap extends Power { Tap(String id, int cooldown) { super(id, Kind.TAP, cooldown); } }
    private abstract static class Hold extends Power { Hold(String id, int cooldown) { super(id, Kind.HOLD, cooldown); } @Override public boolean tracked() { return true; } }

    /** With the staff in hand they hit harder. */
    private static float strong(ServerPlayer p) { return Loadout.of(p).wears(ModContent.CORE_STAFF.get()) ? 1.4f : 1; }
    private static void hurt(ServerPlayer p, LivingEntity e, float damage) { Shock.hurt(p, e, damage * strong(p)); }

    static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }
    static void effect(ServerPlayer p, LivingEntity e, Holder<MobEffect> what, int ticks, int level) { e.addEffect(new MobEffectInstance(what, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), p); }
    static void ring(ServerPlayer p, Vec3 at, Vec3 facing, int color, double size) { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at, facing, color, (float) size)); }
    private static boolean boss(LivingEntity e) { return e.getMaxHealth() >= 100; }
    private static void dust(ServerPlayer p, Core c, Vec3 at, int n, double spread) { Fx.puff(p, Fx.dust(c.color, 1.3f), at, n, spread, 0); }

    // ---------------------------------------------------------------- tether: everything hangs together

    /** You take hold of a place and pull yourself there. */
    static final class TetherStep extends Tap {
        TetherStep() { super("tether_step", 30); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 was = p.position().add(0, 1, 0);
            if (!dev.herovr.magic.Spells.blink(p, aim, 32)) { Fx.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.5f); return; }
            Vec3 now = p.position().add(0, 1, 0);
            PowerServer.cushion(p, 60);
            Net.beam(p, was, now, 0xB0000000 | Core.TETHER.color, 0.05f, 9);
            for (int i = 0; i < 6; i++) ring(p, was.lerp(now, i / 5.0), now.subtract(was).normalize(), Core.TETHER.color, 0.9 - i * 0.1);
            dust(p, Core.TETHER, now, 20, 0.4);
        }
    }

    /** They circle you for four seconds and then fly off the way you look. Arrows too. */
    static final class TetherOrbit extends Tap {
        TetherOrbit() { super("tether_orbit", 220); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            List<Entity> all = new ArrayList<>();
            for (Entity e : Shock.near(p, p.position().add(0, 1, 0), 10)) if (e instanceof LivingEntity l && !boss(l) || e instanceof Projectile s && s.getOwner() != p) all.add(e);
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 1f, 0.6f);
            ring(p, p.position().add(0, 0.2, 0), UP, Core.TETHER.color, 10);
            Later.repeat(p, 1, n -> {
                Vec3 c = p.position().add(0, 1.6 * p.getScale(), 0);
                boolean go = n >= 80;
                for (int i = 0; i < all.size(); i++) {
                    Entity e = all.get(i);
                    if (!e.isAlive()) continue;
                    if (go) {
                        Shock.shove(e, p.getLookAngle().scale(2).add(0, 0.25, 0));
                        if (e instanceof LivingEntity l) hurt(p, l, 9); else if (e instanceof Projectile s) s.setOwner(p);
                        continue;
                    }
                    double a = n * 0.16 + i * Math.PI * 2 / all.size();
                    Vec3 to = c.add(Math.cos(a) * 3.4, Math.sin(n * 0.12 + i) * 0.7, Math.sin(a) * 3.4).subtract(middle(e)).scale(0.32);
                    e.setDeltaMovement(to.length() > 1.4 ? to.normalize().scale(1.4) : to);
                    e.hurtMarked = true;
                    e.fallDistance = 0;
                    if (n % 4 == 0) dust(p, Core.TETHER, middle(e), 2, 0.2);
                }
                if (go) { Fx.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.2f, 0.7f); Net.buzz(p, 2, 0.25f, 1f); }
                else if (n % 10 == 0) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 1f, 0.8f + n * 0.01f);
                return !go;
            });
        }
    }

    // ---------------------------------------------------------------- echo: everything happens twice

    private static final Map<UUID, Long> ECHOES = new HashMap<>();
    private static boolean echoing;

    static final class EchoStrike extends Tap {
        EchoStrike() { super("echo_strike", 400); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            ECHOES.put(p.getUUID(), p.level().getGameTime() + 200);
            Fx.sound(p, SoundEvents.BELL_RESONATE, 1f, 1.4f);
            ring(p, p.position().add(0, 1, 0), UP, Core.ECHO.color, 2);
            Later.repeat(p, 5, n -> { dust(p, Core.ECHO, p.position().add(0, 1, 0), 3, 0.4); return n < 40; });
        }
    }

    /** From SetPowers: p did this much to e. A second later it happens again. */
    static void struck(ServerPlayer p, LivingEntity e, float amount) {
        if (echoing || amount < 1 || ECHOES.getOrDefault(p.getUUID(), 0L) < p.level().getGameTime()) return;
        Later.repeat(p, 20, n -> {
            if (n == 0) return true;
            if (!e.isAlive()) return false;
            echoing = true;
            try { Shock.hurt(p, e, amount * 0.7f); } finally { echoing = false; }
            dust(p, Core.ECHO, middle(e), 14, 0.4);
            ring(p, middle(e), p.getLookAngle(), Core.ECHO.color, 0.9);
            Fx.sound(p, middle(e), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.7f);
            return false;
        });
    }

    /** A dome in which time crawls, for them. */
    static final class EchoField extends Tap {
        EchoField() { super("echo_field", 260); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 32, 0.8).at();
            Fx.sound(p, at, SoundEvents.BELL_BLOCK, 1.3f, 0.5f);
            Later.repeat(p, 1, n -> {
                if (n % 10 == 0) for (int i = 0; i < 3; i++) ring(p, at.add(0, 0.2 + i * 1.8, 0), UP, Core.ECHO.color, 5.5 - i * i * 0.7);
                for (Entity e : Shock.near(p, at, 5.5)) {
                    if (e instanceof Projectile s && s.getOwner() != p && s.getDeltaMovement().length() > 0.12) { s.setDeltaMovement(s.getDeltaMovement().scale(0.35)); s.hurtMarked = true; }
                    if (!(e instanceof LivingEntity l)) continue;
                    if (n % 10 == 0) { effect(p, l, MobEffects.MOVEMENT_SLOWDOWN, 20, 5); effect(p, l, MobEffects.WEAKNESS, 20, 1); effect(p, l, MobEffects.DIG_SLOWDOWN, 20, 3); }
                    if (l.getDeltaMovement().y < -0.1) { l.setDeltaMovement(l.getDeltaMovement().multiply(0.5, 0.4, 0.5)); l.hurtMarked = true; }
                }
                if (n % 20 == 0) Fx.sound(p, at, SoundEvents.NOTE_BLOCK_HAT.value(), 1f, n % 40 == 0 ? 0.6f : 0.5f);
                return n < 140;
            });
        }
    }

    // ---------------------------------------------------------------- mirage: nothing is what it was

    static final class MirageSwap extends Tap {
        MirageSwap() { super("mirage_swap", 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!(Ray.cast(p, aim, 36, 1).entity() instanceof LivingEntity e) || boss(e) || e.isPassenger() || e instanceof Player o && !p.canHarmPlayer(o)) { Fx.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.6f); return; }
            Vec3 me = p.position(), it = e.position();
            for (Vec3 v : List.of(me, it)) { dust(p, Core.MIRAGE, v.add(0, 1, 0), 26, 0.4); ring(p, v.add(0, 1, 0), UP, Core.MIRAGE.color, 1.3); }
            PowerServer.cushion(p, 60);
            p.teleportTo(p.serverLevel(), it.x, it.y, it.z, p.getYRot(), p.getXRot());
            e.teleportTo(me.x, me.y, me.z);
            if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
            effect(p, e, MobEffects.CONFUSION, 100, 0);
            effect(p, e, MobEffects.WEAKNESS, 100, 1);
            hurt(p, e, 3);
            Fx.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.2f);
            Net.buzz(p, 2, 0.2f, 0.8f);
        }
    }

    /** Whatever that was, now it's a chicken. (Or a pig, or a frog.) It remembers after fifteen seconds. */
    static final class MirageMorph extends Tap {
        MirageMorph() { super("mirage_morph", 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 26, 0.9);
            Net.beam(p, Fx.nozzle(p, aim), hit.at(), 0xC0000000 | Core.MIRAGE.color, 0.07f, 7);
            Fx.sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 1.5f);
            if (!(hit.entity() instanceof Mob m)) return;
            if (!(m instanceof Enemy) || boss(m) || m.hasCustomName() || Infected.allied(m, p)) { hurt(p, m, 6); return; } // not somebody's
            morph(p, m);
        }

        static void morph(ServerPlayer p, Mob m) {
            ServerLevel l = p.serverLevel();
            EntityType<? extends Mob> into = List.of(EntityType.CHICKEN, EntityType.PIG, EntityType.FROG, EntityType.RABBIT).get(p.getRandom().nextInt(4));
            Mob now = into.create(l);
            CompoundTag was = new CompoundTag();
            if (now == null || !m.saveAsPassenger(was)) return;
            now.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0);
            m.discard();
            l.addFreshEntity(now);
            poof(p, now);
            Later.repeat(p, 1, n -> {
                if (!now.isAlive()) return false; // that was that
                if (n % 20 == 0) dust(p, Core.MIRAGE, middle(now), 3, 0.3);
                if (n < 300) return true;
                Entity back = EntityType.loadEntityRecursive(was, l, e -> { e.moveTo(now.getX(), now.getY(), now.getZ(), now.getYRot(), 0); return e; });
                poof(p, now);
                now.discard();
                if (back != null) l.tryAddFreshEntityWithPassengers(back);
                return false;
            });
        }

        private static void poof(ServerPlayer p, Entity e) {
            Fx.puff(p, ParticleTypes.POOF, middle(e), 16, 0.4, 0.05);
            dust(p, Core.MIRAGE, middle(e), 20, 0.5);
            Fx.sound(p, e.position(), SoundEvents.CHICKEN_EGG, 1.2f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- forge: plain strength

    static final class ForgeBeam extends Hold {
        ForgeBeam() { super("forge_beam", 40); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 100) return;
            Aim a = PowerServer.aim(p, side);
            Vec3 from = Fx.nozzle(p, a), far = p.level().clip(new ClipContext(a.pos(), a.pos().add(a.dir().scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            float wide = 0.05f + 0.05f * Math.min(1, ticks / 30f);
            Net.beam(p, from, far, 0x70000000 | Core.FORGE.color, wide * 2, 2);
            Net.beam(p, from, far, 0xF0FFFFFF, wide * 0.7f, 2);
            if (ticks % 2 == 0) { Fx.puff(p, ParticleTypes.FLAME, far, 3, 0.15, 0.05); Fx.puff(p, ParticleTypes.LAVA, far, 1, 0.1, 0); }
            if (ticks % 6 == 0) { Fx.sound(p, SoundEvents.BLAZE_SHOOT, 0.4f, 0.6f); Net.buzz(p, side.ordinal(), 0.1f, 0.5f + wide * 3); }
            if (ticks % 4 != 0) return;
            for (LivingEntity e : Fx.living(p, a.pos().lerp(far, 0.5), a.pos().distanceTo(far) / 2 + 2)) if (e.getBoundingBox().inflate(0.35).clip(a.pos(), far).isPresent()) {
                hurt(p, e, 3 + 3 * Math.min(1, ticks / 40f)); // the longer, the hotter
                e.igniteForTicks(60);
            }
        }
    }

    static final class ForgeShatter extends Tap {
        ForgeShatter() { super("forge_shatter", 130); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 24, 0.6).at();
            var floor = p.level().clip(new ClipContext(at.add(0, 0.6, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 c = floor.getLocation();
            for (int r = 0; r < 3; r++) for (int i = 0; i < 5 + r * 4; i++) {
                double a = i * Math.PI * 2 / (5 + r * 4) + r;
                Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a));
                Net.show(p, new Net.Show(Net.Show.SPIKE, p.getId(), c.add(o.scale(0.6 + r * 1.7)).add(0, -0.1, 0), UP.add(o.scale(0.5 + r * 0.25)), Core.FORGE.color, 2.4f - r * 0.5f));
            }
            Shock.ring(p, c, 5.5, 18 * strong(p), 0.9);
            ring(p, c.add(0, 0.2, 0), UP, Core.FORGE.color, 6.5);
            Fx.puff(p, ParticleTypes.EXPLOSION, c.add(0, 0.6, 0), 5, 1.2, 0);
            Fx.sound(p, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.5f);
            Fx.sound(p, c, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.8f);
            Net.buzz(p, 2, 0.4f, 1f);
        }
    }

    // ---------------------------------------------------------------- dream

    /** Six seconds, or until somebody wakes them. That hurts. */
    static void sleep(ServerPlayer p, LivingEntity e) {
        if (boss(e)) { effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 80, 2); return; }
        if (e instanceof Player) { effect(p, e, MobEffects.BLINDNESS, 60, 0); effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 60, 5); return; }
        float[] health = {e.getHealth()};
        Later.repeat(p, 1, n -> {
            if (!e.isAlive()) return false;
            if (e.getHealth() < health[0] - 0.5f && n > 2) { hurt(p, e, 8); dust(p, Core.DREAM, middle(e), 16, 0.4); return false; }
            health[0] = e.getHealth();
            e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
            e.setXRot(60);
            if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
            if (n % 10 == 0) { effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 15, 9); effect(p, e, MobEffects.WEAKNESS, 15, 9); }
            if (n % 12 == 0) Fx.puff(p, ParticleTypes.NOTE, e.getEyePosition().add(0, 0.6, 0), 1, 0.1, 0);
            return n < 120;
        });
    }

    static final class DreamSleep extends Tap {
        DreamSleep() { super("dream_sleep", 180); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 from = aim.pos();
            for (LivingEntity e : Fx.living(p, from, 14)) {
                Vec3 to = middle(e).subtract(from);
                if ((to.length() < 2 || to.normalize().dot(aim.dir()) > 0.6) && p.hasLineOfSight(e)) sleep(p, e);
            }
            Vec3 r = aim.dir().cross(UP).normalize();
            for (int i = -8; i <= 8; i++) for (int k = 1; k < 5; k++) dust(p, Core.DREAM, from.add(aim.dir().scale(k * 2.4)).add(r.scale(i * 0.13 * k * 2)), 1, 0.15);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.6f);
            Fx.sound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 0.7f);
        }
    }

    static final class DreamFright extends Tap {
        DreamFright() { super("dream_fright", 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.SOUL_ESCAPE.value(), 2f, 0.6f);
            Fx.sound(p, SoundEvents.WARDEN_ROAR, 0.6f, 1.5f);
            Later.repeat(p, 1, n -> { ring(p, aim.pos().add(aim.dir().scale(1 + n * 1.7)), aim.dir(), Core.DREAM.color, 0.6 + n * 0.5); return n < 6; });
            var all = Fx.living(p, aim.pos(), 14);
            all.removeIf(e -> { Vec3 to = middle(e).subtract(aim.pos()); return to.length() > 2 && to.normalize().dot(aim.dir()) < 0.5 || boss(e); });
            for (LivingEntity e : all) { hurt(p, e, 5); effect(p, e, MobEffects.WEAKNESS, 120, 2); Shock.shove(e, aim.dir().scale(0.6).add(0, 0.3, 0)); }
            Later.repeat(p, 5, n -> { // run!
                for (LivingEntity e : all) if (e.isAlive() && e instanceof Mob m) {
                    m.setTarget(null);
                    Vec3 to = m.position().add(ShieldBlock.flat(m.position().subtract(p.position())).scale(9));
                    m.getNavigation().moveTo(to.x, to.y, to.z, 1.7);
                    if (n % 3 == 0) Fx.puff(p, ParticleTypes.SOUL, m.getEyePosition(), 1, 0.2, 0.02);
                }
                return n < 24;
            });
        }
    }

    // ---------------------------------------------------------------- bloom

    static final class BloomBurst extends Tap {
        BloomBurst() { super("bloom_burst", 260); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(9), e -> e == p || e instanceof Player o && !p.canHarmPlayer(o) || e instanceof TamableAnimal t && t.isTame() || Infected.allied(e, p))) {
                e.heal(12);
                effect(p, e, MobEffects.ABSORPTION, 400, 1);
                effect(p, e, MobEffects.REGENERATION, 100, 1);
            }
            Fx.sound(p, SoundEvents.AZALEA_LEAVES_PLACE, 1.5f, 0.7f);
            Fx.sound(p, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.3f);
            BlockPos c = p.blockPosition();
            Later.repeat(p, 3, n -> { // it runs outwards
                ring(p, c.getCenter().add(0, -0.3, 0), UP, Core.BLOOM.color, 1 + n * 1.5);
                for (int i = 0; i < 6 + n * 3; i++) {
                    double a = p.getRandom().nextDouble() * 6.28;
                    BlockPos b = c.offset((int) Math.round(Math.cos(a) * n * 1.5), 0, (int) Math.round(Math.sin(a) * n * 1.5));
                    for (int y = 1; y >= -2; y--) if (p.mayBuild() && grows(p.level().getBlockState(b.above(y))) && p.level().mayInteract(p, b.above(y)) && BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), p.level(), b.above(y))) break;
                    Fx.puff(p, i % 3 == 0 ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.HAPPY_VILLAGER, b.getCenter().add(0, 0.3, 0), 1, 0.3, 0);
                }
                return n < 5;
            });
            Net.buzz(p, 2, 0.3f, 0.5f);
        }
    }

    /** What you'd want to grow, not the whole lawn. */
    private static boolean grows(net.minecraft.world.level.block.state.BlockState s) { return s.is(net.minecraft.tags.BlockTags.CROPS) || s.is(net.minecraft.tags.BlockTags.SAPLINGS) || s.getBlock() instanceof net.minecraft.world.level.block.SweetBerryBushBlock; }

    /** Their strength runs over to you. */
    static final class BloomDrain extends Hold {
        BloomDrain() { super("bloom_drain", 20); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 120) return;
            Aim a = PowerServer.aim(p, side);
            if (!(Ray.cast(p, a, 18, 1.2).entity() instanceof LivingEntity e)) return;
            Vec3 to = Fx.nozzle(p, a), from = middle(e);
            double k = ticks % 8 / 8.0;
            for (int i = 0; i < 3; i++) dust(p, i == 0 ? Core.NOVA : Core.BLOOM, from.lerp(to, (k + i / 3.0) % 1).add(0, Math.sin(k * 6 + i * 2) * 0.25, 0), 1, 0.05);
            Net.beam(p, from, to, 0x60000000 | Core.BLOOM.color, 0.03f, 2);
            if (ticks % 6 != 0) return;
            hurt(p, e, 2.5f);
            p.heal(1);
            Fx.sound(p, SoundEvents.HONEY_DRINK, 0.4f, 1.3f);
            Net.buzz(p, side.ordinal(), 0.08f, 0.4f);
        }
    }

    // ---------------------------------------------------------------- nova

    /** A little sun. The longer you hold it the bigger it gets. */
    static final class NovaOrb extends Hold {
        NovaOrb() { super("nova_orb", 60); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim a = PowerServer.aim(p, side);
            float k = Math.min(1, ticks / 40f);
            Vec3 c = Fx.nozzle(p, a).add(a.dir().scale(0.2 + 0.3 * k));
            Fx.puff(p, ParticleTypes.END_ROD, c, 1 + (int) (k * 3), 0.05 + 0.18 * k, 0.01);
            if (ticks % 2 == 0) dust(p, Core.values()[p.getRandom().nextInt(7)], c, 1, 0.1 + 0.25 * k);
            if (ticks % 6 == 0) { Fx.sound(p, SoundEvents.BEACON_AMBIENT, 0.8f, 0.8f + k); Net.buzz(p, side.ordinal(), 0.1f, 0.2f + 0.6f * k); }
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            float k = Math.min(1, ticks / 40f);
            Fx.sound(p, SoundEvents.WIND_CHARGE_THROW, 1f, 0.6f);
            PowerShot.spell(p, new ItemStack(Items.NETHER_STAR), Fx.nozzle(p, aim), aim.dir(), 1.5f, at -> {
                double r = 3 + 3 * k;
                for (LivingEntity e : Fx.living(p, at, r)) { hurt(p, e, 7 + 19 * k); Shock.shove(e, middle(e).subtract(at).normalize().scale(0.6 + k).add(0, 0.35, 0)); e.igniteForTicks(60); }
                Fx.puff(p, ParticleTypes.FLASH, at, 1, 0, 0);
                Fx.puff(p, ParticleTypes.END_ROD, at, (int) (30 + 50 * k), 0.3, 0.25);
                Fx.puff(p, ParticleTypes.EXPLOSION, at, 2 + (int) (4 * k), r * 0.3, 0);
                for (int i = 0; i < 3; i++) ring(p, at, List.of(UP, new Vec3(1, 0, 0), new Vec3(0, 0, 1)).get(i), Core.NOVA.color, r);
                Fx.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 1.3f, 1.2f - 0.5f * k);
                Net.buzz(p, 2, 0.3f, 0.5f + 0.5f * k);
            });
        }
    }

    /** For six seconds nothing can hurt you, and nobody can stand near you. */
    static final class NovaHalo extends Tap {
        NovaHalo() { super("nova_halo", 600); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.TOTEM_USE, 0.6f, 1.4f);
            effect(p, p, MobEffects.DAMAGE_RESISTANCE, 120, 4);
            effect(p, p, MobEffects.FIRE_RESISTANCE, 120, 0);
            p.clearFire();
            Later.repeat(p, 1, n -> {
                Vec3 c = p.position().add(0, p.getBbHeight() * 0.55, 0);
                for (int i = 0; i < 3; i++) { double a = n * 0.35 + i * 2.09, y = Math.sin(n * 0.2 + i) * 0.7; Fx.puff(p, ParticleTypes.END_ROD, c.add(Math.cos(a) * 1.3, y, Math.sin(a) * 1.3), 1, 0, 0); }
                if (n % 20 == 0) ring(p, c, UP, Core.NOVA.color, 1.8);
                if (n % 10 == 0) for (LivingEntity e : Fx.living(p, c, 3.2)) { hurt(p, e, 3); e.igniteForTicks(60); Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.7).add(0, 0.2, 0)); }
                return n < 120;
            });
        }
    }

    // ---------------------------------------------------------------- what the devices do by themselves

    /** A bolt of light for every core you wear, and one that's always there. */
    static final class CoreBolt extends Tap {
        CoreBolt() { super("core_bolt", 9); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            List<Core> all = new ArrayList<>(CoreDevice.worn(p));
            Ray hit = Ray.cast(p, aim, 40, 0.5);
            Vec3 from = Fx.nozzle(p, aim), r = aim.dir().cross(Math.abs(aim.dir().y) > 0.95 ? new Vec3(1, 0, 0) : UP).normalize(), u = r.cross(aim.dir());
            for (int i = 0; i <= all.size(); i++) {
                double a = i * Math.PI * 2 / Math.max(1, all.size());
                Vec3 o = i == 0 ? Vec3.ZERO : r.scale(Math.cos(a) * 0.22).add(u.scale(Math.sin(a) * 0.22));
                Net.beam(p, from.add(o), hit.at(), 0xD0000000 | (i == 0 ? 0xE8F0FF : all.get(i - 1).color), i == 0 ? 0.035f : 0.022f, 5);
            }
            Fx.puff(p, ParticleTypes.END_ROD, hit.at(), 4 + all.size() * 2, 0.1, 0.08);
            if (hit.entity() instanceof LivingEntity e) { hurt(p, e, 4 + 1.2f * all.size()); Shock.shove(e, aim.dir().scale(0.2).add(0, 0.08, 0)); }
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.2f + p.getRandom().nextFloat() * 0.4f);
            Fx.sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.4f, 2f);
            Net.buzz(p, side.ordinal(), 0.08f, 0.6f);
        }
    }

    static final class StaffSlam extends Tap {
        StaffSlam() { super("staff_slam", 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            List<Core> all = new ArrayList<>(CoreDevice.worn(p));
            double r = 4 + all.size() * 0.4;
            Shock.ring(p, p.position(), r, (7 + 1.5f * all.size()) * strong(p), 0.65);
            for (int i = 0; i <= all.size(); i++) ring(p, p.position().add(0, 0.15 + i * 0.12, 0), UP, i == 0 ? 0xE8F0FF : all.get(i - 1).color, r - i * 0.3);
            Fx.sound(p, SoundEvents.MACE_SMASH_GROUND, 1.2f, 0.8f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.7f);
            Net.buzz(p, 2, 0.25f, 1f);
        }
    }

    /** The cores leave their sockets and circle you. */
    static final class CoreOrbit extends Power {
        CoreOrbit() { super("core_orbit", Kind.TOGGLE, 0); }

        @Override
        public void onTick(ServerPlayer p) {
            List<Core> all = new ArrayList<>(CoreDevice.worn(p));
            if (all.isEmpty()) return;
            int n = p.tickCount;
            Vec3 c = p.position().add(0, 0.9 * p.getScale(), 0);
            for (int i = 0; i < all.size(); i++) {
                double a = n * 0.22 + i * Math.PI * 2 / all.size();
                Vec3 at = c.add(Math.cos(a) * 2, Math.sin(n * 0.1 + i) * 0.35, Math.sin(a) * 2);
                if ((n + i) % 7 == 0) Fx.puff(p, Fx.dust(all.get(i).color, 0.8f), at, 1, 0.04, 0); // the cores themselves: client/GearRender
                if (n % 3 != 0) continue;
                for (Entity e : Shock.near(p, at, 0.9)) {
                    if (e instanceof Projectile s && s.getOwner() != p) { s.setDeltaMovement(at.subtract(c).normalize().scale(0.8)); s.hurtMarked = true; dust(p, all.get(i), s.position(), 8, 0.2); }
                    else if (e instanceof LivingEntity l && PowerServer.ready(p, id.withSuffix("/" + e.getId()), 12)) { hurt(p, l, 4); Shock.shove(l, at.subtract(c).normalize().scale(0.35).add(0, 0.12, 0)); Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_HIT, 1f, 1.4f); }
                }
            }
        }
    }

    // ---------------------------------------------------------------- all seven

    private static final Map<UUID, Integer> LIGHT = new HashMap<>();

    /**
     * Needs all seven cores on you. Hold until every one has lit up, then let go. In VR you hold your hand up over your head
     * for it. It takes half of what you have left.
     */
    static final class Convergence extends Hold {
        static final int FULL = 70;
        Convergence() { super("convergence", 20); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            LIGHT.put(p.getUUID(), 0);
            int n = CoreDevice.worn(p).size();
            if (n < Core.values().length) p.displayClientMessage(Component.translatable("message.herovr.cores", n, Core.values().length), true);
            else if (PowerServer.waitLeft(p, id) > 0) p.displayClientMessage(Component.translatable("message.herovr.cores_tired", PowerServer.waitLeft(p, id) / 20), true);
        }

        private boolean can(ServerPlayer p) { return CoreDevice.worn(p).size() == Core.values().length && PowerServer.waitLeft(p, id) <= 0; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (!can(p)) return;
            Aim a = PowerServer.aim(p, side);
            int now = LIGHT.getOrDefault(p.getUUID(), 0);
            if (VR.isVR(p) && a.pos().y < p.getEyePosition().y + 0.05 * p.getScale()) {
                if (ticks % 30 == 10) p.displayClientMessage(Component.translatable("message.herovr.raise"), true);
                return;
            }
            LIGHT.put(p.getUUID(), ++now);
            Vec3 c = VR.isVR(p) ? a.pos() : p.position().add(0, 2.5 * p.getScale(), 0);
            for (Core k : Core.values()) {
                if (now < k.ordinal() * FULL / 7) continue;
                double t = now * 0.25 + k.ordinal() * Math.PI * 2 / 7, r = 0.7 + 0.15 * Math.sin(now * 0.3);
                Vec3 at = c.add(Math.cos(t) * r, Math.sin(now * 0.2 + k.ordinal()) * 0.15, Math.sin(t) * r);
                Fx.puff(p, Fx.dust(k.color, 1.8f), at, 2, 0.03, 0);
                if (now % 5 == 0) Net.beam(p, at, c, 0x90000000 | k.color, 0.03f, 6);
                if (now == k.ordinal() * FULL / 7 + 1) { Fx.sound(p, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5f, 0.6f + k.ordinal() * 0.2f); Net.buzz(p, 2, 0.2f, 0.3f + k.ordinal() * 0.1f); ring(p, c, UP, k.color, 1 + k.ordinal() * 0.6); }
            }
            if (now % 10 == 0) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 2f, 0.6f + now / (float) FULL);
            if (now >= FULL && now % 4 == 0) Net.buzz(p, 2, 0.1f, 1f);
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            Integer lit = LIGHT.remove(p.getUUID());
            if (lit == null || lit < FULL || !can(p)) { if (lit != null && lit > 5) Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 1f, 1.3f); return; }
            PowerServer.setWait(p, id, 20 * 150);
            Vec3 c = p.position().add(0, 1, 0);
            Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 3f, 0.5f);
            Fx.sound(p, SoundEvents.TOTEM_USE, 2f, 0.6f);
            Fx.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.5f);
            Fx.puff(p, ParticleTypes.FLASH, c, 3, 0.5, 0);
            for (LivingEntity e : Fx.living(p, c, 36)) {
                if (!(e instanceof Enemy) && !(e instanceof Player)) continue; // the cows did nothing
                Core k = Core.values()[p.getRandom().nextInt(7)];
                Net.beam(p, c, middle(e), 0xD0000000 | k.color, 0.09f, 16);
                Shock.hurt(p, e, e instanceof Player ? 14 : 80);
                dust(p, k, middle(e), 30, 0.5);
                Fx.puff(p, ParticleTypes.END_ROD, middle(e), 14, 0.4, 0.12);
            }
            Later.repeat(p, 2, n -> { ring(p, c.add(0, -0.8, 0), UP, Core.values()[n % 7].color, 4 + n * 4.5); return n < 7; });
            p.setHealth(Math.max(1, p.getHealth() / 2));
            effect(p, p, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);
            Net.buzz(p, 2, 0.9f, 1f);
            Awards.give(p, "convergence");
        }
    }

    // ---------------------------------------------------------------- the axe has one too

    /** What a core adds when something with it in hits. */
    static void touch(ServerPlayer p, Core c, Vec3 at) {
        dust(p, c, at, 24, 0.7);
        ring(p, at, UP, c.color, 2.6);
        for (LivingEntity e : Fx.living(p, at, 4)) switch (c) {
            case TETHER -> Shock.shove(e, at.subtract(middle(e)).scale(0.35).add(0, 0.2, 0));
            case ECHO -> { effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 100, 4); effect(p, e, MobEffects.WEAKNESS, 100, 1); }
            case MIRAGE -> { if (e instanceof Mob m && m instanceof Enemy && !boss(m) && !m.hasCustomName() && m.isAlive() && p.getRandom().nextInt(3) == 0) MirageMorph.morph(p, m); else effect(p, e, MobEffects.CONFUSION, 120, 0); }
            case FORGE -> { Shock.hurt(p, e, 7); e.igniteForTicks(80); }
            case DREAM -> sleep(p, e);
            case BLOOM -> { Shock.hurt(p, e, 2); p.heal(3); }
            case NOVA -> { Shock.hurt(p, e, 4); Shock.shove(e, middle(e).subtract(at).normalize().scale(1.1).add(0, 0.4, 0)); }
        }
    }

    // ---------------------------------------------------------------- where they come from

    /** A star comes down this far away, with a core in it you don't have yet. */
    public static boolean star(ServerPlayer p, double far) {
        ServerLevel l = p.serverLevel();
        List<Core> want = new ArrayList<>(List.of(Core.values()));
        want.removeAll(CoreDevice.worn(p));
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            want.removeAll(Core.in(s));
            if (s.getItem() instanceof dev.herovr.cosmic.CoreItem c) want.remove(c.core);
        }
        Core core = want.isEmpty() ? Core.values()[p.getRandom().nextInt(7)] : want.get(p.getRandom().nextInt(want.size()));
        for (int tries = 0; tries < 24; tries++) {
            double a = tries == 0 ? Math.toRadians(p.getYRot() + 90) : p.getRandom().nextDouble() * Math.PI * 2; // in front of you, so you see it
            int x = (int) Math.floor(p.getX() + Math.cos(a) * far), z = (int) Math.floor(p.getZ() + Math.sin(a) * far);
            if (!l.isPositionEntityTicking(new BlockPos(x, p.getBlockY(), z))) continue;
            double off = 14; // steeper where it would start in a part of the world that's standing still
            while (off > 0 && !l.isPositionEntityTicking(BlockPos.containing(x + Math.cos(a) * off, p.getBlockY(), z + Math.sin(a) * off))) off -= 3.5;
            Vec3 ground = new Vec3(x + 0.5, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
            Vec3 from = ground.add(Math.cos(a) * off, 50, Math.sin(a) * off), dir = ground.subtract(from).normalize();
            PowerShot rock = PowerShot.spell(p, core.item(), from, dir, 1.7f, at -> landed(p, l, at, core));
            Fx.sound(p, from, SoundEvents.TRIDENT_RIPTIDE_3.value(), 4f, 0.6f);
            Later.repeat(p, 1, n -> {
                if (rock.isRemoved() || n > 60) return false;
                Fx.far(p, Fx.dust(core.color, 3f), rock.position(), 14, 0.35, 0);
                Fx.far(p, ParticleTypes.END_ROD, rock.position(), 6, 0.3, 0.03);
                return true;
            });
            return true;
        }
        return false;
    }

    private static void landed(ServerPlayer p, ServerLevel l, Vec3 at, Core core) {
        Fx.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 3f, 0.9f);
        Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 3f, 0.6f);
        Fx.far(p, ParticleTypes.FLASH, at, 1, 0, 0);
        Fx.far(p, ParticleTypes.END_ROD, at, 70, 0.4, 0.3);
        for (int i = 1; i < 4; i++) ring(p, at.add(0, 0.2 * i, 0), UP, core.color, i * 2);
        ItemEntity it = new ItemEntity(l, at.x, at.y + 0.6, at.z, core.item(), 0, 0.25, 0);
        it.setGlowingTag(true);
        it.setUnlimitedLifetime();
        it.setInvulnerable(true);
        l.addFreshEntity(it);
        if (l.getDifficulty() == Difficulty.PEACEFUL) return;
        for (int i = 0; i < 2; i++) { // they came with it
            Mob m = EntityType.STRAY.spawn(l, BlockPos.containing(at.add(i * 3 - 1.5, 0.6, l.random.nextGaussian())), MobSpawnType.EVENT);
            if (m == null) continue;
            m.setCustomName(Component.translatable("entity.herovr.star_guard").withColor(core.color));
            effect(p, m, MobEffects.DAMAGE_BOOST, 20 * 600, 0);
            effect(p, m, MobEffects.HEALTH_BOOST, 20 * 600, 4);
            m.heal(20);
            m.setTarget(p);
        }
        p.sendSystemMessage(Component.translatable("message.herovr.star", core.item().getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    static void forget(ServerPlayer p) { ECHOES.remove(p.getUUID()); LIGHT.remove(p.getUUID()); AxeAbilities.HANDS.remove(p.getUUID()); }
}
