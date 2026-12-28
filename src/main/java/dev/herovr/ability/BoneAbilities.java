package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.gear.Upgrades;
import dev.herovr.net.Net;
import dev.herovr.suit.MechMode;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The Bone Armor: hands out of the ground, the dead, and bones to spare. How it climbs onto you is in client/mech/MechLooks. */
public final class BoneAbilities {
    private BoneAbilities() {}

    /** What can be thrown, in this order. */
    public static final List<MechMode.Piece> SPARE = List.of(MechMode.Piece.SHOULDER_R, MechMode.Piece.SHOULDER_L, MechMode.Piece.THIGH_R, MechMode.Piece.THIGH_L);
    /** Ticks until a thrown one is back. */
    private static final int AWAY = 120;
    /** Hands hold for this long. */
    private static final int HOLD = 70;
    private static final Map<UUID, int[]> OUT = new HashMap<>();
    private static final Map<UUID, List<Mob>> DEAD = new HashMap<>();

    /** The floor under a place, or null if there's none close by. */
    private static Vec3 floor(ServerPlayer p, Vec3 at, double down) {
        var hit = p.level().clip(new ClipContext(at.add(0, 0.6, 0), at.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** Dirt flying where something comes out of the ground. */
    private static void dig(ServerPlayer p, Vec3 at, int n) {
        var under = p.level().getBlockState(net.minecraft.core.BlockPos.containing(at.subtract(0, 0.3, 0)));
        if (!under.isAir()) p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.1, at.z, n, 0.3, 0.1, 0.3, 0.1);
    }

    /** Bony hands reach out of the ground, for as long as given. who: the entity they hold on to, or -1. */
    private static void hands(ServerPlayer p, int who, Vec3 at, double wide, int ticks) {
        Net.show(p, new Net.Show(Net.Show.HANDS, who, at, new Vec3(wide, 0, 0), 0, ticks));
        dig(p, at, 14);
    }

    // ---------------------------------------------------------------- the ground takes them

    /** Holds whoever is there; the one you point at gets dragged down. */
    static final class GraveGrip extends Ability {
        GraveGrip() { super(HeroVR.id("grave_grip"), Kind.TAP, 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 26, 0.7);
            Vec3 at = hit.entity() != null ? hit.entity().position() : hit.at().subtract(aim.dir().scale(0.3));
            Vec3 f = floor(p, at, 8);
            Vec3 c = f == null ? at : f;
            LivingEntity main = hit.entity() instanceof LivingEntity e ? e : null;
            List<LivingEntity> held = new ArrayList<>();
            for (LivingEntity e : Fx.living(p, c, 3.6)) {
                if (held.size() >= 8 || Infected.allied(e, p) || floor(p, e.position(), 1.6) == null) continue;
                held.add(e);
            }
            if (main == null) main = held.stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(c))).orElse(null);
            Fx.sound(p, c, SoundEvents.ROOTED_DIRT_BREAK, 1.6f, 0.5f);
            Fx.sound(p, c, SoundEvents.SKELETON_AMBIENT, 1.2f, 0.6f);
            if (held.isEmpty()) { if (f != null) hands(p, -1, c, 1.4, 30); return; }
            int lasts = Upgrades.last(HOLD);
            for (LivingEntity e : held) grip(p, e, e == main, lasts);
        }
    }

    private static void grip(ServerPlayer p, LivingEntity e, boolean down, int lasts) {
        Vec3 from = floor(p, e.position(), 1.6), at = from == null ? e.position() : from;
        // too big, or a player (their own game says where they are): only held
        boolean sinks = down && e instanceof Mob && e.getBbHeight() < 3.2 && e.getMaxHealth() < 150;
        double deep = e.getBbHeight() * 0.68;
        hands(p, e.getId(), at, e.getBbWidth() / 2 + 0.16, lasts);
        Later.repeat(p, 1, n -> {
            if (!e.isAlive() || e.level() != p.level()) return false;
            if (n >= lasts) { if (sinks) e.setPos(at); return false; }
            if (e instanceof Player) {
                if (n % 10 == 0) for (var x : List.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.JUMP)) e.addEffect(new MobEffectInstance(x, 14, x == MobEffects.JUMP ? 200 : 6, false, false), p);
            } else {
                double k = !sinks || n < 8 ? 0 : Math.min(1, (n - 8) / 26.0), up = sinks ? Math.clamp((n - lasts + 9) / 9.0, 0, 1) : 0; // at the end it lets go
                e.setPos(at.x, at.y - deep * k * k * (3 - 2 * k) * (1 - up), at.z);
                e.setDeltaMovement(Vec3.ZERO);
                e.fallDistance = 0;
                if (e instanceof Mob m) m.getNavigation().stop();
            }
            if (n % 12 == 8) {
                Shock.hurt(p, e, down ? 5 : 2);
                e.setDeltaMovement(Vec3.ZERO);
                dig(p, at, 8);
                Fx.sound(p, at, down ? SoundEvents.ROOTED_DIRT_BREAK : SoundEvents.SKELETON_STEP, 1f, 0.6f);
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- get up

    /** Three skeletons climb out of the ground and fight for you, for a while. */
    static final class RaiseDead extends Ability {
        private static final int RISE = 26;
        RaiseDead() { super(HeroVR.id("raise_dead"), Kind.TAP, 420); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            lie(p);
            List<Mob> mine = new ArrayList<>();
            Vec3 f = new Vec3(aim.dir().x, 0, aim.dir().z), fwd = f.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : f.normalize(), r = new Vec3(-fwd.z, 0, fwd.x);
            for (int i = -1; i <= 1; i++) {
                Vec3 want = p.position().add(fwd.scale(i == 0 ? 2.9 : 2.1)).add(r.scale(i * 1.7));
                var wall = p.level().clip(new ClipContext(p.getEyePosition(), want.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 on = wall.getType() == HitResult.Type.MISS ? floor(p, want.add(0, 0.6, 0), 4) : null, at = on == null ? p.position() : on;
                Mob m = EntityType.SKELETON.create(p.serverLevel());
                if (m == null) continue;
                CompoundTag t = new CompoundTag();
                m.saveWithoutId(t);
                t.putString("DeathLootTable", "minecraft:empty"); // no bones to be made out of this
                m.load(t);
                m.moveTo(at.x, at.y - 2, at.z, p.getYRot(), 0);
                m.setYBodyRot(p.getYRot());
                m.setYHeadRot(p.getYRot());
                m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i == 0 ? Items.IRON_AXE : i < 0 ? Items.IRON_SWORD : Items.BOW));
                m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET)); // against the sun
                for (var s : EquipmentSlot.values()) m.setDropChance(s, 0);
                m.setInvulnerable(true); // while there's earth round its head
                m.addTag(Symbiotes.SPAWNLING);
                p.serverLevel().addFreshEntity(m);
                Infected.infect(m, p, -1, Upgrades.last(20 * 40));
                mine.add(m);
                hands(p, -1, at, 0.45, RISE + 6);
                Later.repeat(p, 1, n -> {
                    if (!m.isAlive()) return false;
                    // in heaves
                    double k = Math.min(1, (n + 1) / (double) RISE) * 4, part = k - Math.floor(k), e = Math.min(1, (Math.floor(k) + part * part * (3 - 2 * part)) / 4);
                    m.setPos(at.x, at.y - 2 * (1 - e), at.z);
                    m.setDeltaMovement(Vec3.ZERO);
                    m.setYBodyRot(m.getYRot());
                    if (n % 7 == 0) { dig(p, at, 10); Fx.sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1f, 0.6f); }
                    if (n + 1 < RISE) return true;
                    m.setInvulnerable(false);
                    return false;
                });
            }
            DEAD.put(p.getUUID(), mine);
            Fx.sound(p, SoundEvents.EVOKER_PREPARE_SUMMON, 0.8f, 0.7f);
            Fx.sound(p, SoundEvents.SKELETON_HURT, 1f, 0.5f);
            Net.buzz(p, 2, 0.5f, 0.4f);
        }
    }

    /** The ones from before go back to rest. */
    private static void lie(ServerPlayer p) {
        List<Mob> old = DEAD.remove(p.getUUID());
        if (old != null) for (Mob m : old) if (m.isAlive()) { m.discard(); if (m.level() == p.level()) Fx.puff(p, ParticleTypes.POOF, m.position().add(0, 1, 0), 10, 0.3, 0.02); }
    }

    // ---------------------------------------------------------------- bones to spare

    /** Off your own armor, and hard. It leaves you open until it has crawled back. */
    static final class BoneThrow extends Ability {
        BoneThrow() { super(HeroVR.id("bone_throw"), Kind.TAP, 12); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            int out = p.getData(ModContent.BONES_OUT);
            MechMode.Piece q = null;
            for (var x : SPARE) if ((out & 1 << x.ordinal()) == 0 && (q == null || x.name().endsWith(side == Side.RIGHT ? "_R" : "_L") && !q.name().endsWith(side == Side.RIGHT ? "_R" : "_L"))) q = x;
            if (q == null) { p.displayClientMessage(Component.translatable("message.herovr.no_bones"), true); Fx.sound(p, SoundEvents.SKELETON_STEP, 0.7f, 1.6f); return; }
            OUT.computeIfAbsent(p.getUUID(), k -> new int[MechMode.Piece.values().length])[q.ordinal()] = AWAY;
            missing(p, out | 1 << q.ordinal());
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0, false, false, true));
            PowerShot.fire(p, PowerShot.Kind.BONE, ModContent.BONE_SHARD.toStack(), Fx.nozzle(p, aim), aim.dir(), 2.4f);
            Fx.sound(p, SoundEvents.SKELETON_HURT, 1f, 0.7f);
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
            Net.buzz(p, side == Side.RIGHT ? 1 : 0, 0.15f, 1f);
        }
    }

    private static final net.minecraft.resources.ResourceLocation GAPS = HeroVR.id("bones_out");

    private static void missing(ServerPlayer p, int out) {
        p.setData(ModContent.BONES_OUT, out);
        int n = Integer.bitCount(out);
        Fx.modify(p, Attributes.ARMOR, GAPS, -4 * n, AttributeModifier.Operation.ADD_VALUE);
        Fx.modify(p, Attributes.ARMOR_TOUGHNESS, GAPS, -2 * n, AttributeModifier.Operation.ADD_VALUE);
    }

    /** While it's on. */
    static void tick(ServerPlayer p) {
        int[] left = OUT.get(p.getUUID());
        if (left != null) {
            int out = p.getData(ModContent.BONES_OUT), now = out;
            for (int i = 0; i < left.length; i++) if (left[i] > 0 && --left[i] == 0) now &= ~(1 << i);
            if (now != out) { missing(p, now); Fx.sound(p, SoundEvents.SKELETON_STEP, 1f, 0.8f); }
        }
        // the dead take you for one of them, unless you hit them
        if (p.tickCount % 10 == 0) for (LivingEntity e : Fx.living(p, p.position(), 24))
            if (e instanceof Mob m && m.getTarget() == p && m.getLastHurtByMob() != p && m.getType().is(EntityTypeTags.UNDEAD) && m.getMaxHealth() < 100) DuskAbilities.lose(p, m);
    }

    /** Taken off. */
    static void off(ServerPlayer p) {
        OUT.remove(p.getUUID());
        if (p.getData(ModContent.BONES_OUT) != 0) missing(p, 0);
    }

    static void forget(ServerPlayer p) { OUT.remove(p.getUUID()); lie(p); }

    // ---------------------------------------------------------------- more bones

    /** Slow as a tortoise and as hard to crack; and every blow is heavier. */
    static final class Ossuary extends Timed {
        Ossuary() { super(HeroVR.id("ossuary"), 220, 300); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            if (on) { dig(p, p.position(), 30); Fx.sound(p, SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.5f); }
            else for (var x : List.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.DAMAGE_RESISTANCE, MobEffects.DAMAGE_BOOST)) p.removeEffect(x);
            Fx.sound(p, SoundEvents.SKELETON_HURT, 1.2f, on ? 0.5f : 0.9f);
            Fx.sound(p, SoundEvents.BONE_BLOCK_PLACE, 1.4f, on ? 0.6f : 1f);
            Net.buzz(p, 2, 0.5f, on ? 1 : 0.4f);
        }

        @Override
        void during(ServerPlayer p) {
            if (p.tickCount % 10 != 0) return;
            give(p, MobEffects.MOVEMENT_SLOWDOWN, 2);
            give(p, MobEffects.DAMAGE_RESISTANCE, 2);
            give(p, MobEffects.DAMAGE_BOOST, 2);
        }

        private static void give(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what, int level) { p.addEffect(new MobEffectInstance(what, 25, level, false, false, true)); }
    }
}
