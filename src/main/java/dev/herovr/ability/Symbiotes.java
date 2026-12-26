package dev.herovr.ability;

import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.net.Net;
import dev.herovr.suit.MechItem;
import dev.herovr.suit.MechMode;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Living suits: the bond that grows between you, what they can't stand, and the ones still out there. */
public final class Symbiotes {
    private Symbiotes() {}

    /** What wild ones come in, and the suits' slime. */
    static final int[] COLORS = {0x14181C, 0x8A1420, 0x3E7A1E, 0x3A4A66, 0x5A2A8A};
    static final String SPAWNLING = "herovr.spawnling";

    // ---------------------------------------------------------------- the bond

    /** How much fighting together it takes for each level. */
    private static final int[] LEVELS = {0, 120, 400, 900, 1800};

    public static int level(int points) {
        int n = 0;
        while (n < LEVELS.length && points >= LEVELS[n]) n++;
        return n;
    }

    static int level(ServerPlayer p) { return level(p.getData(ModContent.BOND)); }

    /** The symbiote they're wearing, or null. */
    static MechMode worn(ServerPlayer p) {
        MechMode m = Mechs.in(p);
        return m != null && m.symbiote() ? m : null;
    }

    static void hello(ServerPlayer p) {
        if (worn(p) != null) p.displayClientMessage(Component.translatable("message.herovr.bond", level(p), LEVELS.length).withStyle(ChatFormatting.GREEN), true);
    }

    /** You hurt something while wearing one. */
    static void fought(ServerPlayer p, float damage) {
        if (worn(p) == null) return;
        int was = p.getData(ModContent.BOND), now = Math.min(LEVELS[LEVELS.length - 1], was + Math.clamp(Math.round(damage / 2), 1, 10));
        if (now == was) return;
        p.setData(ModContent.BOND, now);
        int n = level(now);
        if (n == level(was)) return;
        Mechs.armor(p, true); // stronger right away
        p.sendSystemMessage(Component.translatable("message.herovr.bond_up", n, LEVELS.length).withStyle(ChatFormatting.GREEN));
        Fx.sound(p, SoundEvents.WARDEN_ROAR, 0.5f, 1.7f);
        Fx.sound(p, SoundEvents.PLAYER_LEVELUP, 0.6f, 0.6f);
        Net.buzz(p, 2, 0.5f, 1f);
        p.heal(8);
        if (n == LEVELS.length) Awards.give(p, "bond");
    }

    static void tick(ServerPlayer p) {
        MechMode m = worn(p);
        if (m == null) return;
        int level = level(p);
        if (p.tickCount % (m == MechMode.REMEDY ? 24 : 52 - level * 7) == 0 && !p.isOnFire() && p.getHealth() < p.getMaxHealth()) p.heal(1); // it looks after you
        if (p.tickCount % 10 != 0) return;
        BlockPos at = p.blockPosition();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var chunk = p.serverLevel().getChunkSource().getChunkNow((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            if (chunk == null) continue;
            for (var b : chunk.getBlockEntities().values()) if (b instanceof BellBlockEntity bell && bell.shaking && b.getBlockPos().distSqr(at) < 12 * 12) { shriek(p); return; }
        }
    }

    // ---------------------------------------------------------------- noise and fire

    /** Too loud: it recoils, and for three seconds it's no use to you. */
    static void shriek(ServerPlayer p) {
        if (worn(p) == null || !PowerServer.ready(p, HeroVR.id("shriek"), 70)) return;
        p.hurt(p.damageSources().magic(), 3);
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2, false, false));
        if (Loadout.of(p).own(GearSlot.SUIT).getItem() instanceof MechItem i) for (Ability a : i.abilities) PowerServer.setWait(p, a.id, 60);
        Fx.sound(p, SoundEvents.WARDEN_HURT, 0.8f, 1.8f);
        Fx.puff(p, Fx.dust(0x14181C, 1.5f), p.position().add(0, 1, 0), 30, 0.6, 0);
        Net.buzz(p, 2, 0.4f, 1f);
        p.displayClientMessage(Component.translatable("message.herovr.too_loud").withStyle(ChatFormatting.RED), true);
    }

    /** Something very loud, somebody's doing. */
    static void noise(ServerPlayer by, Vec3 at, double radius) {
        for (LivingEntity e : by.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius), e -> e != by && e.isAlive())) {
            if (e instanceof ServerPlayer o) { if (by.canHarmPlayer(o)) shriek(o); }
            else if (Infected.of(e) != null && !Infected.allied(e, by)) {
                Shock.hurt(by, e, 6);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, false), by);
            }
        }
    }

    /** What a symbiote makes of getting hurt, on people and on creatures. */
    static float hurt(LivingEntity e, net.minecraft.world.damagesource.DamageSource src, float amount) {
        boolean on = e instanceof ServerPlayer p ? worn(p) != null : Infected.of(e) != null && Infected.of(e).color() >= 0;
        if (!on) return amount;
        if (src.is(DamageTypeTags.IS_FIRE)) return amount * 2;
        if (src.is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) { if (e instanceof ServerPlayer p) shriek(p); return amount * 1.5f; }
        return amount;
    }

    // ---------------------------------------------------------------- the wild ones

    /** Every so often, around one player. */
    static void wild(ServerPlayer p) {
        if ((p.tickCount + p.getId()) % 400 != 0 || !HeroConfig.WILD_SYMBIOTES.get()) return;
        ServerLevel l = p.serverLevel();
        if (l.getDifficulty() == Difficulty.PEACEFUL || !l.dimensionType().natural() || !l.isNight() || p.isSpectator()) return;
        var r = p.getRandom();
        if (r.nextInt(5) == 0) {
            List<Monster> near = l.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(44, 24, 44), m -> m.isAlive() && Infected.of(m) == null && m.distanceToSqr(p) > 100 && m.getMaxHealth() < 60);
            if (!near.isEmpty()) Infected.infect(near.get(r.nextInt(near.size())), null, COLORS[r.nextInt(COLORS.length)], 0);
        }
        if (r.nextInt(110) == 0 && l.canSeeSky(p.blockPosition())) meteor(p, 24 + r.nextInt(20));
    }

    /** One comes down out of the sky, not far away: slime to scrape up, and what came with it. It breaks nothing. */
    public static boolean meteor(ServerPlayer p, double far) {
        ServerLevel l = p.serverLevel();
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        int x = (int) Math.floor(p.getX() + Math.cos(a) * far), z = (int) Math.floor(p.getZ() + Math.sin(a) * far);
        if (!l.isPositionEntityTicking(new BlockPos(x, p.getBlockY(), z))) return false;
        Vec3 ground = new Vec3(x + 0.5, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
        // slanting in, but steeper where it would start in a part of the world that's standing still
        double off = 22;
        while (off > 0 && !l.isPositionEntityTicking(BlockPos.containing(ground.x - Math.cos(a + 1) * off, p.getBlockY(), ground.z - Math.sin(a + 1) * off))) off -= 5.5;
        Vec3 from = ground.add(-Math.cos(a + 1) * off, 46, -Math.sin(a + 1) * off), dir = ground.subtract(from).normalize();
        PowerShot rock = PowerShot.spell(p, new ItemStack(Items.MAGMA_BLOCK), from, dir, 1.5f, at -> crash(p, l, at));
        p.displayClientMessage(Component.translatable("message.herovr.meteor").withStyle(ChatFormatting.GOLD), true);
        Fx.sound(p, from, SoundEvents.TRIDENT_RIPTIDE_3.value(), 4f, 0.4f);
        Later.repeat(p, 1, n -> {
            if (rock.isRemoved() || n > 60) return false;
            Fx.far(p, ParticleTypes.FLAME, rock.position(), 14, 0.35, 0.03);
            Fx.far(p, ParticleTypes.LARGE_SMOKE, rock.position(), 5, 0.4, 0.02);
            return true;
        });
        return true;
    }

    private static void crash(ServerPlayer p, ServerLevel l, Vec3 at) {
        var r = l.getRandom();
        Fx.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 4f, 0.6f);
        Fx.far(p, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        Fx.far(p, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.add(0, 0.6, 0), 14, 0.6, 0.02);
        Fx.far(p, Fx.dust(0x14181C, 2.5f), at.add(0, 0.5, 0), 60, 1.8, 0);
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(4))) { e.hurt(l.damageSources().fallingBlock(e), 8); Shock.shove(e, e.position().subtract(at).normalize().scale(0.9).add(0, 0.5, 0)); }
        for (int i = 0; i < 26; i++) {
            BlockPos b = BlockPos.containing(at.x + r.nextGaussian() * 1.6, at.y + 1.2, at.z + r.nextGaussian() * 1.6);
            for (int down = 0; down < 5 && l.getBlockState(b.below()).isAir(); down++) b = b.below();
            var goo = ModContent.GOO.get().defaultBlockState();
            if (l.getBlockState(b).isAir() && goo.canSurvive(l, b)) l.setBlockAndUpdate(b, goo);
        }
        int color = COLORS[r.nextInt(COLORS.length)];
        if (l.getDifficulty() != Difficulty.PEACEFUL) for (int i = 0; i < 2 + r.nextInt(2); i++) {
            Mob m = EntityType.HUSK.spawn(l, BlockPos.containing(at.add(r.nextGaussian() * 1.5, 0.6, r.nextGaussian() * 1.5)), MobSpawnType.EVENT);
            if (m != null) Infected.infect(m, null, color, 0);
        }
        Awards.give(p, "meteor");
    }

    /** A wild one died: there's something left of it. */
    public static void died(LivingEntity e) {
        Infected i = Infected.of(e);
        if (i == null || i.color() < 0 || i.owner().isPresent() || !(e.level() instanceof ServerLevel)) return;
        e.spawnAtLocation(new ItemStack(ModContent.SAMPLE.get(), 1 + e.getRandom().nextInt(2)));
    }
}
