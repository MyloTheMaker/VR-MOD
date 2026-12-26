package dev.herovr.ability;

import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Side;
import dev.herovr.magic.Spells;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** What the newer spells do. Their patterns are in magic/Spells. None of it breaks blocks. */
public final class SpellEffects {
    private SpellEffects() {}

    private static int color(ServerPlayer p) { return Fx.color(p, GearSlot.TOME, 0xBE78FF); }
    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }
    private static boolean boss(Entity e) { return e instanceof LivingEntity l && !(e instanceof Player) && l.getMaxHealth() >= 100; }

    /** The ground under a spot, or null if it's too far down. */
    @Nullable
    private static Vec3 ground(ServerPlayer p, Vec3 at, double deep) {
        HitResult h = p.level().clip(new ClipContext(at.add(0, 0.6, 0), at.add(0, -deep, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return h.getType() == HitResult.Type.MISS ? null : h.getLocation();
    }

    /** Who the aim is on. For a spell that landed somewhere, whoever is nearest to there. */
    @Nullable
    private static LivingEntity who(ServerPlayer p, Aim aim, double range) {
        if (!Spells.landed()) return Ray.cast(p, aim, range, 0.8).entity() instanceof LivingEntity e ? e : null;
        Vec3 at = Spells.spot(p, aim);
        LivingEntity best = null;
        for (LivingEntity e : Fx.living(p, at, 4)) if (best == null || middle(e).distanceToSqr(at) < middle(best).distanceToSqr(at)) best = e;
        return best;
    }

    /** Where the aim ends, or where the spell landed. */
    private static Vec3 point(ServerPlayer p, Aim aim, double range, double wide) { return Spells.landed() ? Spells.spot(p, aim) : Ray.cast(p, aim, range, wide).at(); }

    private static void effect(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what, int ticks, int level, ServerPlayer by) { e.addEffect(new MobEffectInstance(what, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), by); }

    // ---------------------------------------------------------------- flying ones

    public static boolean iceLance(ServerPlayer p, Side side, Aim aim) {
        Consumer<Vec3> then = Spells.takeLanding();
        PowerShot.spell(p, Items.BLUE_ICE.getDefaultInstance(), aim.pos(), aim.dir(), 2.2f, at -> {
            for (LivingEntity e : Fx.living(p, at, 2)) { Shock.hurt(p, e, 7); FrostAbilities.chill(p, e, 400); }
            Fx.puff(p, ParticleTypes.SNOWFLAKE, at, 30, 0.4, 0.12);
            Fx.sound(p, at, SoundEvents.GLASS_BREAK, 1f, 0.8f);
            if (then != null) then.accept(at);
        });
        Fx.sound(p, SoundEvents.PLAYER_HURT_FREEZE, 0.8f, 1.5f);
        return true;
    }

    public static boolean meteor(ServerPlayer p, Side side, Aim aim) {
        Vec3 hit = Ray.cast(p, aim, 48, 0.8).at(), at = ground(p, hit, 30);
        if (at == null) return false;
        Consumer<Vec3> then = Spells.takeLanding();
        // out of the sky a bit behind you, or from just under the ceiling
        Vec3 up = at.add(ShieldBlock.flat(aim.dir()).scale(-8)).add(0, 24, 0);
        Vec3 from = p.level().clip(new ClipContext(at.add(0, 0.5, 0), up, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation(), dir = at.subtract(from).normalize();
        from = from.add(dir.scale(0.5));
        var shot = PowerShot.spell(p, Items.MAGMA_BLOCK.getDefaultInstance(), from, dir, 1.5f, end -> {
            for (LivingEntity e : Fx.living(p, end, 4.2)) {
                Shock.hurt(p, e, 14);
                e.igniteForSeconds(5);
                Shock.shove(e, middle(e).subtract(end).normalize().scale(1.1).add(0, 0.4, 0));
            }
            Fx.puff(p, ParticleTypes.EXPLOSION_EMITTER, end, 1, 0, 0);
            Fx.puff(p, ParticleTypes.LAVA, end, 24, 0.5, 0);
            Fx.sound(p, end, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.7f);
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), end.add(0, 0.2, 0), new Vec3(0, 1, 0), 0xFF8A30, 6));
            if (then != null) then.accept(end);
        });
        Later.repeat(p, 1, n -> {
            if (shot.isRemoved()) return false;
            Fx.far(p, ParticleTypes.FLAME, shot.position(), 8, 0.35, 0.02);
            Fx.far(p, ParticleTypes.LARGE_SMOKE, shot.position(), 3, 0.3, 0.01);
            return n < 60;
        });
        Fx.sound(p, at, SoundEvents.BLAZE_SHOOT, 1.5f, 0.5f);
        return true;
    }

    /** Four glowing darts that find their own way. */
    public static boolean missiles(ServerPlayer p, Side side, Aim aim) {
        Later.repeat(p, 3, n -> {
            Vec3 from = n == 0 ? aim.pos() : p.getEyePosition().add(Fx.jitter(p.getRandom(), 0.3));
            PowerShot.fire(p, PowerShot.Kind.STAR, Items.AMETHYST_SHARD.getDefaultInstance(), from, aim.dir().add(Fx.jitter(p.getRandom(), 0.18)).normalize(), 1.1f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f + n * 0.15f);
            return n < 3;
        });
        return true;
    }

    // ---------------------------------------------------------------- where you aim

    public static boolean blackHole(ServerPlayer p, Side side, Aim aim) {
        Vec3 c = point(p, aim, 24, 0.8).subtract(aim.dir().scale(0.8)).add(0, 1, 0);
        Fx.sound(p, c, SoundEvents.END_PORTAL_SPAWN, 0.5f, 1.8f);
        var dust = Fx.dust(color(p), 1.1f);
        var dark = Fx.dust(0x08040F, 3.2f);
        Later.repeat(p, 1, n -> {
            if (n < 60) {
                Fx.puff(p, dark, c, 6, 0.22, 0);
                for (int i = 0; i < 6; i++) {
                    double a = n * 0.35 + i * Math.PI / 3, r = 3.2 - (n * 0.11 + i * 0.4) % 2.8;
                    Fx.puff(p, i % 2 == 0 ? dust : ParticleTypes.PORTAL, c.add(Math.cos(a) * r, Math.sin(a * 0.5) * 0.3, Math.sin(a) * r), 1, 0, 0);
                }
                for (Entity e : Shock.near(p, c, 8)) {
                    if (boss(e) || !(e instanceof LivingEntity || e instanceof ItemEntity || e instanceof Projectile)) continue;
                    Vec3 to = c.subtract(middle(e));
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.8).add(to.normalize().scale(Math.min(0.22, to.length() * 0.2))));
                    e.hurtMarked = true;
                    e.fallDistance = 0;
                    if (n % 10 == 9 && e instanceof LivingEntity && to.length() < 1.8) Shock.hurt(p, e, 2);
                }
                if (n % 12 == 0) Fx.sound(p, c, SoundEvents.PORTAL_AMBIENT, 0.6f, 1.6f);
                return true;
            }
            for (LivingEntity e : Fx.living(p, c, 4)) { Shock.hurt(p, e, 8); Shock.shove(e, middle(e).subtract(c).normalize().scale(1.4).add(0, 0.3, 0)); }
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), c, new Vec3(0, 1, 0), color(p), 5));
            Fx.puff(p, ParticleTypes.REVERSE_PORTAL, c, 60, 0.3, 0.4);
            Fx.sound(p, c, SoundEvents.GENERIC_EXPLODE.value(), 1f, 1.5f);
            return false;
        });
        return true;
    }

    public static boolean tornado(ServerPlayer p, Side side, Aim aim) {
        Vec3 way = ShieldBlock.flat(aim.dir());
        Vec3 first = ground(p, Spells.landed() ? aim.pos() : p.position().add(way.scale(2.5)), 8);
        if (first == null) return false;
        Vec3[] at = {first};
        Later.repeat(p, 1, n -> {
            Vec3 next = ground(p, at[0].add(way.scale(0.2)).add(0, 1, 0), 6);
            if (next != null) at[0] = next;
            Vec3 c = at[0];
            for (int i = 0; i < 9; i++) {
                double y = (n * 0.23 + i * 0.6) % 5.4, r = 0.35 + y * 0.32, a = n * 0.55 + i * 2.1;
                Fx.fly(p, i % 3 == 0 ? ParticleTypes.POOF : ParticleTypes.CLOUD, c.add(Math.cos(a) * r, y, Math.sin(a) * r), new Vec3(-Math.sin(a) * 0.2, 0.05, Math.cos(a) * 0.2));
            }
            for (Entity e : Shock.near(p, c.add(0, 1.5, 0), 3)) {
                if (boss(e) || !(e instanceof LivingEntity || e instanceof ItemEntity)) continue;
                Vec3 out = ShieldBlock.flat(e.position().subtract(c));
                double lift = e.getY() - c.y < 3.5 ? 0.28 : -0.02;
                e.setDeltaMovement(new Vec3(-out.z, 0, out.x).scale(0.5).subtract(out.scale(0.22)).add(way.scale(0.2)).add(0, lift, 0));
                e.hurtMarked = true;
                e.fallDistance = 0;
                if (n % 10 == 5 && e instanceof LivingEntity) Shock.hurt(p, e, 2);
            }
            if (n % 8 == 0) Fx.sound(p, c, SoundEvents.PHANTOM_FLAP, 0.9f, 0.5f);
            return n < 110;
        });
        return true;
    }

    public static boolean chainSpark(ServerPlayer p, Side side, Aim aim) {
        LivingEntity e = who(p, aim, 28);
        if (e == null) return false;
        Set<Integer> done = new HashSet<>();
        LivingEntity[] now = {e};
        Vec3[] from = {Fx.nozzle(p, aim)};
        Later.repeat(p, 2, n -> {
            LivingEntity hit = now[0];
            done.add(hit.getId());
            Vec3 at = middle(hit);
            Fx.zigzag(p, from[0], at, color(p));
            Shock.hurt(p, hit, Math.max(4, 9 - n));
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at, 8, 0.25, 0.2);
            Fx.sound(p, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4f, 1.6f + n * 0.05f);
            from[0] = at;
            now[0] = null;
            for (LivingEntity o : Fx.living(p, at, 7)) if (!done.contains(o.getId()) && (now[0] == null || o.distanceToSqr(at) < now[0].distanceToSqr(at))) now[0] = o;
            return n < 6 && now[0] != null;
        });
        return true;
    }

    /** Jaws out of the ground, in a line, or in a ring where it lands. */
    public static boolean fangs(ServerPlayer p, Side side, Aim aim) {
        Vec3 way = ShieldBlock.flat(aim.dir());
        boolean ring = Spells.landed(), any = false;
        for (int i = 0; i < 11; i++) {
            Vec3 at = ring ? aim.pos().add(aim.dir().scale(0.8)).add(i == 0 ? Vec3.ZERO : new Vec3(Math.cos(i * Math.PI / 5) * 1.7, 0, Math.sin(i * Math.PI / 5) * 1.7)) : p.position().add(way.scale(1.6 + i * 1.2));
            Vec3 g = ground(p, at.add(0, 0.6, 0), 5);
            if (g == null) continue;
            p.level().addFreshEntity(new EvokerFangs(p.level(), g.x, g.y, g.z, (float) Math.atan2(way.z, way.x), ring ? 2 : i, p));
            any = true;
        }
        if (any) Fx.sound(p, SoundEvents.EVOKER_PREPARE_ATTACK, 0.6f, 1.5f);
        return any;
    }

    public static boolean drain(ServerPlayer p, Side side, Aim aim) {
        LivingEntity e = who(p, aim, 24);
        if (e == null) return false;
        Vec3 at = middle(e);
        Net.beam(p, Fx.nozzle(p, aim), at, 0xD0C01838, 0.05f, 12);
        Shock.hurt(p, e, 7);
        p.heal(7);
        for (int i = 0; i < 14; i++) { double t = i / 14.0; Fx.fly(p, Fx.dust(0xD02040, 1f), at.lerp(p.position().add(0, 1, 0), t).add(Fx.jitter(p.getRandom(), 0.12)), Vec3.ZERO); }
        Fx.puff(p, ParticleTypes.HEART, p.position().add(0, 2, 0), 3, 0.3, 0);
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.25f, 1.8f);
        return true;
    }

    /** You're there and they're here. */
    public static boolean swap(ServerPlayer p, Side side, Aim aim) {
        LivingEntity e = who(p, aim, 40);
        if (e == null || boss(e) || Shadowed.of(e) != null) return false;
        Vec3 a = p.position(), b = e.position();
        e.stopRiding();
        for (Vec3 at : new Vec3[]{a, b}) Fx.puff(p, ParticleTypes.REVERSE_PORTAL, at.add(0, 1, 0), 30, 0.3, 0.1);
        PowerServer.cushion(p, 60);
        e.teleportTo(a.x, a.y, a.z);
        p.teleportTo(b.x, b.y, b.z);
        SetPowers.jumped(p);
        e.fallDistance = 0;
        Fx.sound(p, a, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.9f);
        Fx.sound(p, b, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.3f);
        return true;
    }

    public static boolean sunburst(ServerPlayer p, Side side, Aim aim) {
        Vec3 c = Spells.spot(p, aim).add(0, 1, 0);
        for (LivingEntity e : Fx.living(p, c, 9)) {
            boolean undead = e.isInvertedHealAndHarm();
            Shock.hurt(p, e, undead ? 13 : 4);
            if (undead) e.igniteForSeconds(6);
            effect(e, MobEffects.BLINDNESS, 80, 0, p);
            effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 2, p);
            effect(e, MobEffects.GLOWING, 160, 0, p);
        }
        Fx.puff(p, ParticleTypes.FLASH, c, 1, 0, 0);
        for (int i = 0; i < 60; i++) Fx.fly(p, ParticleTypes.END_ROD, c, Fx.jitter(p.getRandom(), 1).normalize().scale(0.45));
        Net.show(p, new Net.Show(Net.Show.RING, p.getId(), c.subtract(0, 0.8, 0), new Vec3(0, 1, 0), 0xFFE27A, 9));
        Fx.sound(p, c, SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.9f);
        return true;
    }

    public static boolean iceWall(ServerPlayer p, Side side, Aim aim) {
        Vec3 g = ground(p, point(p, aim, 20, 0.3).subtract(aim.dir().scale(0.2)), 12);
        if (g == null) return false;
        Vec3 way = ShieldBlock.flat(aim.dir()), along = new Vec3(-way.z, 0, way.x);
        Set<BlockPos> done = new HashSet<>();
        for (double x = -3; x <= 3; x += 0.5) for (int y = 0; y < 4 - (Math.abs(x) > 2 ? 1 : 0); y++) {
            BlockPos at = BlockPos.containing(g.add(along.scale(x)).add(0, y + 0.1, 0));
            // never inside anyone
            if (!done.contains(at) && p.level().getEntitiesOfClass(LivingEntity.class, new AABB(at)).isEmpty() && FrostAbilities.lay(p, at)) done.add(at);
        }
        Fx.sound(p, g, SoundEvents.GLASS_PLACE, 1.2f, 0.6f);
        return !done.isEmpty();
    }

    public static boolean tide(ServerPlayer p, Side side, Aim aim) {
        Vec3 way = ShieldBlock.flat(aim.dir()), along = new Vec3(-way.z, 0, way.x), start = Spells.landed() ? aim.pos() : p.position().add(way);
        Set<Integer> hit = new HashSet<>();
        p.clearFire();
        Later.repeat(p, 1, n -> {
            Vec3 c = start.add(way.scale(n * 0.95));
            for (double x = -2.5; x <= 2.5; x += 0.5) {
                double y = 1.3 - x * x * 0.1;
                Fx.fly(p, ParticleTypes.SPLASH, c.add(along.scale(x)).add(0, y * 0.4, 0), way.scale(0.3).add(0, 0.3, 0));
                Fx.puff(p, ParticleTypes.FALLING_WATER, c.add(along.scale(x)).add(0, y, 0), 2, 0.15, 0);
                if (n % 2 == 0) Fx.fly(p, ParticleTypes.CLOUD, c.add(along.scale(x)).add(way.scale(0.4)).add(0, y + 0.1, 0), way.scale(0.35));
            }
            RiptideAbilities.douse(p, c);
            for (Entity e : Shock.near(p, c.add(0, 0.8, 0), 3)) {
                if (Math.abs(e.position().subtract(c).dot(way)) > 1.5 || boss(e)) continue;
                e.clearFire();
                e.setDeltaMovement(way.scale(1).add(0, 0.18, 0));
                e.hurtMarked = true;
                if (e instanceof LivingEntity && hit.add(e.getId())) Shock.hurt(p, e, 5);
            }
            if (n % 4 == 0) Fx.sound(p, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.9f, 0.8f);
            return n < 17;
        });
        return true;
    }

    // ---- chickens. What they were is kept inside the chicken, so it survives a restart.

    private static final String WAS = "herovr_was", UNTIL = "herovr_until";

    public static boolean transmute(ServerPlayer p, Side side, Aim aim) {
        LivingEntity e = who(p, aim, 30);
        if (!(e instanceof Mob m) || boss(e) || e instanceof Chicken || e instanceof OwnableEntity o && o.getOwnerUUID() != null || Shadowed.of(e) != null) return false;
        m.stopRiding();
        m.ejectPassengers();
        CompoundTag tag = new CompoundTag();
        Chicken c = EntityType.CHICKEN.create(p.serverLevel());
        if (c == null || !m.saveAsPassenger(tag)) return false;
        c.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0);
        c.getPersistentData().put(WAS, tag);
        c.getPersistentData().putLong(UNTIL, p.level().getGameTime() + 200);
        m.discard();
        p.level().addFreshEntity(c);
        Fx.puff(p, ParticleTypes.POOF, c.position().add(0, 0.6, 0), 24, 0.3, 0.05);
        Fx.puff(p, Fx.dust(color(p), 1.2f), c.position().add(0, 0.6, 0), 14, 0.4, 0);
        Fx.sound(p, c.position(), SoundEvents.CHICKEN_HURT, 1f, 1f);
        Fx.sound(p, c.position(), SoundEvents.EVOKER_CAST_SPELL, 0.7f, 1.4f);
        return true;
    }

    /** Every tick of every creature: is it time to be yourself again? */
    public static void unchicken(Entity e) {
        if (!(e instanceof Chicken c) || !(c.level() instanceof ServerLevel l) || !c.isAlive() || !c.getPersistentData().contains(WAS) || l.getGameTime() < c.getPersistentData().getLong(UNTIL)) return;
        Entity old = EntityType.loadEntityRecursive(c.getPersistentData().getCompound(WAS), l, x -> { x.moveTo(c.getX(), c.getY(), c.getZ(), c.getYRot(), 0); return x; });
        c.getPersistentData().remove(WAS);
        // most things are wider than a chicken: not into the wall beside it
        if (old != null && !l.noCollision(old)) spot: for (double r : new double[]{0.3, 0.6, 1, 1.5}) for (int i = 0; i < 8; i++) {
            old.setPos(c.getX() + Math.cos(i * Math.PI / 4) * r, c.getY(), c.getZ() + Math.sin(i * Math.PI / 4) * r);
            if (l.noCollision(old)) break spot;
        }
        if (old == null || !l.addFreshEntity(old)) return; // then it's a chicken for good
        c.discard();
        l.sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.6, c.getZ(), 24, 0.3, 0.4, 0.3, 0.05);
        c.playSound(SoundEvents.EVOKER_CAST_SPELL, 0.7f, 0.8f);
    }

    public static boolean growth(ServerPlayer p, Side side, Aim aim) {
        Vec3 at = point(p, aim, 24, 0.1);
        ServerLevel l = p.serverLevel();
        boolean any = false;
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-3, -1, -3), BlockPos.containing(at).offset(3, 2, 3))) {
            var s = l.getBlockState(b);
            if (!(s.getBlock() instanceof BonemealableBlock g) || !p.mayBuild() || !l.mayInteract(p, b) || !g.isValidBonemealTarget(l, b, s)) continue;
            if (s.getBlock() instanceof GrassBlock && p.getRandom().nextInt(14) != 0) continue;
            g.performBonemeal(l, l.random, b.immutable(), s);
            l.levelEvent(1505, b.immutable(), 8);
            any = true;
        }
        if (any) Fx.sound(p, at, SoundEvents.BONE_MEAL_USE, 1.5f, 0.8f);
        return any;
    }

    // ---------------------------------------------------------------- you

    public static boolean haste(ServerPlayer p, Side side, Aim aim) {
        effect(p, MobEffects.MOVEMENT_SPEED, 300, 2, p);
        effect(p, MobEffects.JUMP, 300, 1, p);
        effect(p, MobEffects.DIG_SPEED, 300, 1, p);
        PowerServer.cushion(p, 300);
        swirl(p, ParticleTypes.ELECTRIC_SPARK);
        Fx.sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, 1.6f);
        return true;
    }

    public static boolean skybound(ServerPlayer p, Side side, Aim aim) {
        Vec3 v = SetPowers.velocity(p);
        p.setDeltaMovement(v.x, 1.7, v.z);
        p.hurtMarked = true;
        PowerServer.cushion(p, 260);
        Later.repeat(p, 1, n -> { // only once you come down again
            if (n > 8 && SetPowers.velocity(p).y < 0) { effect(p, MobEffects.SLOW_FALLING, 160, 0, p); return false; }
            Fx.puff(p, ParticleTypes.CLOUD, p.position(), 3, 0.2, 0.02);
            return n < 60;
        });
        Fx.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1f, 0.9f);
        return true;
    }

    public static boolean stoneSkin(ServerPlayer p, Side side, Aim aim) {
        effect(p, MobEffects.DAMAGE_RESISTANCE, 240, 2, p);
        effect(p, MobEffects.FIRE_RESISTANCE, 240, 0, p);
        swirl(p, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
        Fx.sound(p, SoundEvents.DEEPSLATE_PLACE, 1.5f, 0.6f);
        return true;
    }

    private static void swirl(ServerPlayer p, net.minecraft.core.particles.ParticleOptions what) {
        Later.repeat(p, 1, n -> {
            for (int i = 0; i < 4; i++) { double a = n * 0.5 + i * Math.PI / 2; Fx.puff(p, what, p.position().add(Math.cos(a) * 0.8, n * 0.13, Math.sin(a) * 0.8), 1, 0.03, 0); }
            return n < 15;
        });
    }

    /** Everything lying about comes to you. */
    public static boolean gather(ServerPlayer p, Side side, Aim aim) {
        AABB box = p.getBoundingBox().inflate(18);
        if (p.level().getEntities(p, box, e -> e instanceof ItemEntity || e instanceof ExperienceOrb).isEmpty()) return false;
        Fx.sound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 0.6f);
        Later.repeat(p, 1, n -> {
            for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(18), e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) {
                Vec3 to = p.position().add(0, 0.6, 0).subtract(e.position());
                e.setDeltaMovement(to.normalize().scale(Math.min(0.9, 0.25 + to.length() * 0.12)).add(0, 0.05, 0));
                e.hurtMarked = true;
                if (e instanceof ItemEntity i && n == 0 && i.getTarget() == null) i.setNoPickUpDelay();
                if (n % 3 == 0) Fx.puff(p, ParticleTypes.ENCHANT, e.position().add(0, 0.3, 0), 1, 0.05, 0);
            }
            return n < 40;
        });
        return true;
    }

    private static final Map<UUID, Long> PHOENIX = new HashMap<>();

    public static boolean phoenix(ServerPlayer p, Side side, Aim aim) {
        PHOENIX.put(p.getUUID(), p.level().getGameTime() + 1200);
        swirl(p, ParticleTypes.FLAME);
        Fx.sound(p, SoundEvents.FIRECHARGE_USE, 0.8f, 0.6f);
        return true;
    }

    /** They would die now. True: not today. */
    public static boolean rise(ServerPlayer p) {
        Long until = PHOENIX.remove(p.getUUID());
        if (until == null || p.level().getGameTime() > until) return false;
        p.setHealth(10);
        p.removeAllEffects();
        effect(p, MobEffects.FIRE_RESISTANCE, 200, 0, p);
        effect(p, MobEffects.REGENERATION, 100, 1, p);
        Vec3 c = p.position().add(0, 1, 0);
        for (LivingEntity e : Fx.living(p, c, 6)) { Shock.hurt(p, e, 8); e.igniteForSeconds(6); Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(1.4).add(0, 0.4, 0)); }
        for (int i = 0; i < 80; i++) Fx.fly(p, ParticleTypes.FLAME, c, Fx.jitter(p.getRandom(), 1).normalize().scale(0.4));
        Net.show(p, new Net.Show(Net.Show.RING, p.getId(), c, new Vec3(0, 1, 0), 0xFF8A30, 7));
        Fx.sound(p, SoundEvents.TOTEM_USE, 0.8f, 1.2f);
        Fx.sound(p, SoundEvents.BLAZE_SHOOT, 1f, 0.6f);
        return true;
    }

    /** Runs again a moment later, from wherever you are by then. */
    public static void again(ServerPlayer p, Runnable cast) { Later.repeat(p, 12, n -> { if (n == 0) return true; if (p.isAlive()) cast.run(); return false; }); }

    public static void forget(ServerPlayer p) { PHOENIX.remove(p.getUUID()); }
}
