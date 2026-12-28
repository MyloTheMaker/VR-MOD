package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.MechEntity;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.suit.MechItem;
import dev.herovr.suit.MechMode;
import dev.herovr.suit.MechState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Mechanical suits on the server: calling them, wearing them and sending them off. */
public final class Mechs {
    private Mechs() {}

    private static final ResourceLocation ARMOR = HeroVR.id("mech_armor");
    /** The suit each player is in, for when it has to leave after it's already out of the slot. */
    private static final Map<UUID, ItemStack> IN = new HashMap<>();
    /** Sentry suits that are flying in or waiting. */
    private static final Map<UUID, MechEntity> OUT = new HashMap<>();

    public static MechState state(net.minecraft.world.entity.player.Player p) { return p.getData(ModContent.MECH); }
    private static void set(ServerPlayer p, MechState s) { p.setData(ModContent.MECH, s); }

    static boolean is(ServerPlayer p) { return Loadout.of(p).own(GearSlot.SUIT).getItem() instanceof MechItem; }

    /** The suit-up button while you aren't in it. Once more while it's on its way sends it back. */
    static void call(ServerPlayer p) {
        ItemStack stack = Loadout.of(p).own(GearSlot.SUIT).copy();
        MechMode mode = ((MechItem) stack.getItem()).mode;
        MechState now = state(p);
        long time = p.level().getGameTime();
        if (now.phase() == MechState.UP) { // back the way it came, from where it is
            float t = now.time(time - now.start());
            down(p, now.stack(), time - (long) (mode.downTotal() * (1 - t / mode.total)));
            return;
        }
        MechEntity out = OUT.remove(p.getUUID());
        if (out != null && !out.isRemoved()) { out.leave(); Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.6f); return; }
        if (mode.grows() > 0 && !p.level().noCollision(p, p.getDimensions(p.getPose()).scale((float) ((p.getScale() + mode.grows()) / p.getScale())).makeBoundingBox(p.position()).deflate(0.05))) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.herovr.no_room"), true);
            return;
        }
        Net.acted(p, Side.RIGHT, switch (mode.way) { case SENTRY, STRIKE -> Abilities.MECH_SENTRY; case CASE -> Abilities.MECH_CASE; case PARTS, DROP, ORBIT, CRATE, FLYBY, WHIRL, BURROW, MAGNET, CLOCK, CRAWL -> Abilities.MECH_PARTS; default -> Abilities.MECH_NANO; }, true);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.8f);
        if (mode == MechMode.SENTRY) OUT.put(p.getUUID(), MechEntity.call(p, stack));
        else up(p, stack);
    }

    /** From here on it closes around you. */
    public static void up(ServerPlayer p, ItemStack stack) {
        OUT.remove(p.getUUID());
        MechMode mode = ((MechItem) stack.getItem()).mode;
        MechState mine = new MechState(MechState.UP, p.level().getGameTime(), stack.copy());
        set(p, mine);
        PowerServer.cushion(p, mode.total + 40);
        int glow = GearItem.colors(stack).glow();
        if (mode == MechMode.SENTRY) Fx.sound(p, SoundEvents.PISTON_EXTEND, 0.8f, 0.8f);
        Later.repeat(p, 1, n -> {
            if (state(p) != mine) return false;
            if (!ItemStack.isSameItem(Loadout.of(p).own(GearSlot.SUIT), stack)) { down(p, stack, p.level().getGameTime()); return false; }
            noise(p, mode, n + 1, glow, true);
            if (mode.grows() > 0) grow(p, mode, (n + 1) / (double) mode.total);
            if (n + 1 < mode.total) return true;
            set(p, MechState.OFF);
            Loadout l = Loadout.of(p).withOn(Abilities.SUIT_UP, true);
            if (l.builtIn(GearSlot.HEAD)) l = l.withOn(Abilities.VISOR_HUD, true); // the display comes on with the helmet
            if (mode == MechMode.WEAVER && l.builtIn(GearSlot.BACK)) l = l.withOn(Abilities.HELPER_ARMS, true);
            Loadout.set(p, l);
            return false;
        });
    }

    private static void down(ServerPlayer p, ItemStack stack, long start) {
        MechMode mode = ((MechItem) stack.getItem()).mode;
        MechState mine = new MechState(MechState.DOWN, start, stack.copy());
        set(p, mine);
        int glow = GearItem.colors(stack).glow(), from = (int) (p.level().getGameTime() - start), all = mode.downTotal();
        Later.repeat(p, 1, n -> {
            if (state(p) != mine) return false;
            int age = from + n + 1;
            noise(p, mode, Math.round(mode.total * (1 - age / (float) all)), glow, false);
            if (mode.grows() > 0) grow(p, mode, 1 - age / (double) all);
            if (age < all) return true;
            set(p, MechState.OFF);
            if (mode == MechMode.SENTRY) MechEntity.stepOut(p, stack);
            return false;
        });
    }

    private static void grow(ServerPlayer p, MechMode mode, double k) {
        k = Math.clamp(k * 1.25, 0, 1);
        Fx.modify(p, Attributes.SCALE, ARMOR, Math.round(mode.grows() * k * k * (3 - 2 * k) * 100) / 100.0, AttributeModifier.Operation.ADD_VALUE);
    }

    /** What the ones made of pixels sound like. */
    private static void grows(ServerPlayer p, MechMode mode, int t, int glow, boolean up) {
        double h = p.getBbHeight(), k = t / (double) mode.total;
        Vec3 edge = p.position().add(0, h * Math.clamp(k, 0, 1), 0);
        if (t % 8 == 0) Net.buzz(p, 2, 0.08f, 0.3f);
        switch (mode) {
            case SYMBIOTE, RAMPAGE, BLIGHT, BRUTE, HIVE, REMEDY -> {
                if (t % 4 == 0) Fx.sound(p, SoundEvents.SLIME_SQUISH, 0.6f, 0.5f + (float) k * 0.4f);
                if (t % 9 == 0) Fx.sound(p, SoundEvents.SCULK_BLOCK_SPREAD, 1f, 0.7f);
                Fx.puff(p, Fx.dust(0x0C1012, 1f), edge, 2, 0.3, 0);
            }
            case MAGMA -> {
                if (t % 4 == 0) Fx.sound(p, SoundEvents.LAVA_POP, 0.9f, 0.7f + (float) k * 0.5f);
                if (t == mode.total - 6) { Fx.sound(p, SoundEvents.LAVA_EXTINGUISH, 0.7f, 0.8f); Fx.puff(p, ParticleTypes.LARGE_SMOKE, p.position().add(0, h / 2, 0), 16, 0.4, 0.02); }
                if (t % 2 == 0) Fx.puff(p, t % 6 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, edge, 2, 0.3, 0.02);
            }
            case STORM -> {
                if (t == (up ? 1 : mode.total - 1)) {
                    for (int i = 0; i < 3; i++) Fx.zigzag(p, p.position().add(Fx.jitter(p.getRandom(), 2)).add(0, 24, 0), p.position().add(0, h, 0), i == 0 ? 0xFFFFFF : glow);
                    Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1f, 1.3f);
                    Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1f, 1f);
                    Net.buzz(p, 2, 0.4f, 1f);
                }
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, h * (1 - k), 0), 4, 0.35, 0.2);
            }
            case THUNDER -> {
                if (t == 1) { Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.5f, 1f); Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1f, 0.8f); }
                if (t % 5 == 0) Fx.sound(p, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1f, 0.7f + (float) k * 0.4f);
                Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, h * (1 - k), 0), 5, 0.35, 0.25);
            }
            case CRYSTAL -> {
                if (t % 4 == 0) Fx.sound(p, SoundEvents.AMETHYST_CLUSTER_PLACE, 1f, 0.8f + (float) k * 0.7f);
                if (t % 3 == 0) Fx.puff(p, ParticleTypes.END_ROD, edge, 1, 0.35, 0.01);
            }
            case WEAVER -> { if (t % 3 == 0) Fx.sound(p, SoundEvents.WOOL_PLACE, 0.6f, 1.4f + (float) k * 0.5f); if (t % 10 == 0) Fx.sound(p, SoundEvents.SPIDER_STEP, 0.6f, 1.4f); }
            case PHANTOM -> {
                if (t % 6 == 0) Fx.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.4f, 0.8f + (float) p.getRandom().nextDouble());
                if (t == mode.total / 2) Fx.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7f, 1.4f);
            }
            default -> {
                if (t % 3 == 0) Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.7f + 1.2f * (float) k);
                if (t % 5 == 0) Fx.sound(p, SoundEvents.CHAIN_PLACE, 0.35f, 1.9f);
                if (t % 2 == 0) Fx.puff(p, Fx.dust(glow, 0.5f), p.position().add(0, h * 0.65, 0), 2, 0.25 + 0.3 * k, 0);
            }
        }
    }

    /** The sounds and sparks of one tick. */
    private static void noise(ServerPlayer p, MechMode mode, int t, int glow, boolean up) {
        if (mode.way.pixels()) { grows(p, mode, t, glow, up); return; }
        if (mode == MechMode.RONIN && t < 34 && t % 5 == 0) Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.4f, 1.1f + t * 0.02f);
        if (mode == MechMode.CASE && t == 5) Fx.sound(p, SoundEvents.IRON_DOOR_OPEN, 0.6f, 1.6f);
        if (mode == MechMode.SENTRY) { if (t == mode.total - 3) clank(p, 0.6, 1.0f, 2); return; }
        if (up) machines(p, mode, t, glow);
        for (MechMode.Piece q : MechMode.Piece.values()) {
            if (mode.locks(q) != t) continue;
            boolean big = q == MechMode.Piece.CHEST || q == MechMode.Piece.HELMET;
            double y = switch (q.part) { case HEAD -> 0.9; case BODY -> 0.65; case ARM_L, ARM_R -> 0.6; default -> q.name().startsWith("BOOT") ? 0.1 : 0.35; };
            if (mode == MechMode.BONES) { crack(p, y, big, q.part == MechMode.Part.ARM_L ? 0 : q.part == MechMode.Part.ARM_R ? 1 : 2); continue; }
            clank(p, y, (up ? 1.15f : 0.9f) + 0.04f * q.ordinal() - (big ? 0.2f : 0), q.part == MechMode.Part.ARM_L ? 0 : q.part == MechMode.Part.ARM_R ? 1 : 2);
            if (mode != MechMode.TITAN) continue;
            Fx.sound(p, SoundEvents.ANVIL_LAND, up ? 0.5f : 0.2f, big ? 0.5f : 0.7f);
            if (up) Fx.puff(p, ParticleTypes.CLOUD, p.position().add(0, 0.1, 0), 8, 0.5, 0.06);
            if (up && big) Net.buzz(p, 2, 0.2f, 1f);
        }
    }

    /** What you hear before the pieces lock on. */
    private static void machines(ServerPlayer p, MechMode mode, int t, int glow) {
        Vec3 c = p.position(), ahead = c.add(Vec3.directionFromRotation(0, p.yBodyRot).scale(3));
        switch (mode) {
            case ARSENAL -> {
                if (t == 2) Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.5f);
                if (t == 14) { Fx.sound(p, ahead, SoundEvents.ANVIL_LAND, 0.7f, 0.5f); Fx.sound(p, ahead, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.3f); Fx.puff(p, ParticleTypes.CLOUD, ahead, 30, 0.6, 0.12); Net.buzz(p, 2, 0.2f, 0.95f); }
                if (t == 17) Fx.sound(p, ahead, SoundEvents.IRON_DOOR_OPEN, 1f, 0.7f);
            }
            case SKYHAWK -> { if (t == 10) Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, 1f, 0.7f); if (t == 6 || t == 14 || t == 22) Fx.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.5f, 0.8f + t * 0.02f); }
            case LEVIATHAN -> {
                if (t % 8 == 1) Fx.sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f, 0.7f + t * 0.006f);
                for (int i = 0; i < 6; i++) { double a = t * 0.35 + i * Math.PI / 3, r = 0.8 + 3.2 * (1 - t / 70.0); Fx.fly(p, i % 2 == 0 ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE_POP, c.add(Math.cos(a) * r, 0.2 + i * 0.3, Math.sin(a) * r), new Vec3(-Math.sin(a) * 0.2, 0.1, Math.cos(a) * 0.2)); }
            }
            case EXCAVATOR -> {
                if (t % 4 == 0 && t < 54) {
                    double a = t * 1.3;
                    var under = p.level().getBlockState(net.minecraft.core.BlockPos.containing(c.subtract(0, 0.2, 0)));
                    if (!under.isAir()) p.serverLevel().sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), c.x + Math.cos(a) * 2.2, c.y + 0.1, c.z + Math.sin(a) * 2.2, 14, 0.3, 0.2, 0.3, 0.2);
                    Fx.sound(p, SoundEvents.GRINDSTONE_USE, 0.5f, 0.6f);
                    Fx.sound(p, SoundEvents.ROOTED_DIRT_BREAK, 0.8f, 0.6f);
                    Net.buzz(p, 2, 0.08f, 0.4f);
                }
            }
            case RAILGUN -> {
                if (t % 5 == 0 && t < 40) Fx.sound(p, SoundEvents.BEACON_AMBIENT, 0.8f, 0.5f + t * 0.03f);
                if (t % 4 == 0 && t > 10) { double a = p.getRandom().nextDouble() * 6.28; Fx.zigzag(p, c.add(Math.cos(a) * 3, 1 + p.getRandom().nextDouble(), Math.sin(a) * 3), c.add(0, 1.1, 0), glow); }
            }
            case BONES -> {
                if (t % 5 == 0 && t < 44) {
                    double a = t * 2.4;
                    Vec3 at = c.add(Math.cos(a) * 2.6, 0.1, Math.sin(a) * 2.6);
                    var under = p.level().getBlockState(net.minecraft.core.BlockPos.containing(at.subtract(0, 0.3, 0)));
                    if (!under.isAir()) p.serverLevel().sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y, at.z, 12, 0.25, 0.1, 0.25, 0.1);
                    Fx.sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 0.9f, 0.6f);
                }
                if (t % 4 == 2) Fx.sound(p, SoundEvents.SKELETON_STEP, 0.7f, 0.7f + p.getRandom().nextFloat() * 0.5f);
                if (t > 26 && t % 6 == 0) Net.buzz(p, 2, 0.07f, 0.5f); // they pull at you
            }
            case CLOCKWORK -> { if (t % 3 == 0) Fx.sound(p, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8f, t % 6 == 0 ? 1.4f : 1.1f); if (t == 72) Fx.sound(p, SoundEvents.BELL_BLOCK, 0.7f, 1.2f); if (t % 9 == 0) Fx.puff(p, ParticleTypes.CLOUD, c.add(0, 1.6, 0), 3, 0.3, 0.02); }
            default -> {}
        }
    }

    private static void crack(ServerPlayer p, double y, boolean big, int hand) {
        Vec3 at = p.position().add(0, y * p.getBbHeight(), 0);
        Fx.sound(p, at, SoundEvents.BONE_BLOCK_PLACE, 1.2f, big ? 0.6f : 0.9f);
        Fx.sound(p, at, SoundEvents.SKELETON_HURT, big ? 0.6f : 0.25f, 0.6f);
        Fx.puff(p, ParticleTypes.WHITE_ASH, at, 8, 0.25, 0.02);
        Net.buzz(p, hand, 0.12f, 0.8f);
    }

    private static void clank(ServerPlayer p, double y, float pitch, int hand) {
        Vec3 at = p.position().add(0, y * p.getBbHeight(), 0);
        Fx.sound(p, at, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, pitch);
        Fx.sound(p, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.35f, pitch + 0.5f);
        Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at, 6, 0.25, 0.12);
        Net.buzz(p, hand, 0.1f, 0.7f);
    }

    // ---------------------------------------------------------------- being in it

    static void on(ServerPlayer p) {
        IN.put(p.getUUID(), Loadout.of(p).own(GearSlot.SUIT).copy());
        PowerServer.cushion(p, 40);
        Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.7f);
        Net.buzz(p, 2, 0.3f, 0.8f);
        armor(p, true);
        Awards.give(p, "mech");
        Symbiotes.hello(p);
    }

    private static final Map<UUID, Double> WALKED = new HashMap<>();

    /** Tons of steel: every step is a stomp, and it steams. */
    private static void stomps(ServerPlayer p, MechMode mode) {
        float heavy = mode.bulk();
        double far = WALKED.getOrDefault(p.getUUID(), 0.0) + (p.onGround() ? SetPowers.velocity(p).horizontalDistance() : 0);
        double s = p.getScale();
        if (far > 2.4) {
            far = 0;
            Fx.sound(p, SoundEvents.IRON_GOLEM_STEP, 1.2f * heavy, 0.9f - 0.4f * heavy);
            Fx.sound(p, SoundEvents.PISTON_CONTRACT, 0.35f, 0.6f + p.getRandom().nextFloat() * 0.15f);
            Fx.puff(p, ParticleTypes.CLOUD, p.position().add(0, 0.05, 0), 5, 0.4, 0.03);
            Net.buzz(p, 2, 0.06f, 0.35f);
        }
        WALKED.put(p.getUUID(), far);
        if (p.tickCount % 12 != 0) return;
        Vec3 back = Vec3.directionFromRotation(0, p.yBodyRot).scale(-0.42 * s), r = Vec3.directionFromRotation(0, p.yBodyRot + 90);
        for (int i = -1; i <= 1; i += 2) Fx.fly(p, ParticleTypes.SMOKE, p.position().add(back).add(r.scale(i * 0.26 * s)).add(0, 1.95 * s, 0), new Vec3(0, 0.06, 0));
        if (p.tickCount % 60 == 0) Fx.sound(p, SoundEvents.MINECART_INSIDE, 0.12f, 0.5f);
    }

    static void tick(ServerPlayer p) {
        ItemStack now = Loadout.of(p).own(GearSlot.SUIT);
        if (!(now.getItem() instanceof MechItem)) return;
        if (!ItemStack.matches(IN.getOrDefault(p.getUUID(), ItemStack.EMPTY), now)) IN.put(p.getUUID(), now.copy());
        armor(p, true);
        PowerServer.cushion(p, 10); // it takes the landing
        if (((MechItem) now.getItem()).mode instanceof MechMode big && big.grows() > 0) stomps(p, big);
        Symbiotes.tick(p);
        if (((MechItem) now.getItem()).mode == MechMode.BONES) BoneAbilities.tick(p);
    }

    /** armor, toughness, how much harder you hit, more health */
    private static double[] stats(MechMode m) {
        return switch (m) {
            case SYMBIOTE -> new double[]{12, 4, 6, 8};
            case TITAN -> new double[]{22, 12, 12, 20};
            case PHANTOM -> new double[]{10, 2, 4, 0};
            case STORM -> new double[]{12, 4, 4, 0};
            case THUNDER -> new double[]{18, 9, 5, 10};
            case CRYSTAL -> new double[]{20, 10, 4, 0};
            case WEAVER -> new double[]{13, 6, 4, 0};
            case BONES -> new double[]{17, 8, 6, 6};
            case RONIN -> new double[]{14, 8, 8, 0};
            case RAMPAGE -> new double[]{11, 4, 9, 6};
            case BLIGHT -> new double[]{12, 4, 5, 8};
            case BRUTE -> new double[]{20, 10, 10, 14};
            case HIVE -> new double[]{12, 4, 5, 8};
            case REMEDY -> new double[]{13, 6, 4, 10};
            case ARSENAL -> new double[]{20, 10, 6, 10};
            case SKYHAWK -> new double[]{13, 6, 4, 0};
            case LEVIATHAN -> new double[]{18, 9, 5, 6};
            case EXCAVATOR -> new double[]{20, 10, 8, 10};
            default -> new double[]{16, 8, 4, 0};
        };
    }

    static void armor(ServerPlayer p, boolean on) {
        MechMode m = on && Loadout.of(p).own(GearSlot.SUIT).getItem() instanceof MechItem i ? i.mode : null;
        double[] s = m == null ? new double[4] : stats(m);
        if (m != null && m.symbiote()) { int more = Symbiotes.level(p) - 1; s[2] += more; s[3] += more * 2; } // the better you know each other
        var add = AttributeModifier.Operation.ADD_VALUE;
        Fx.modify(p, Attributes.ARMOR, ARMOR, s[0], add);
        Fx.modify(p, Attributes.ARMOR_TOUGHNESS, ARMOR, s[1], add);
        Fx.modify(p, Attributes.KNOCKBACK_RESISTANCE, ARMOR, m == null ? 0 : m == MechMode.TITAN ? 1 : 0.5, add);
        Fx.modify(p, Attributes.ATTACK_DAMAGE, ARMOR, s[2], add);
        Fx.modify(p, Attributes.MAX_HEALTH, ARMOR, s[3], add);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        boolean titan = m == MechMode.TITAN;
        if (on) Fx.modify(p, Attributes.SCALE, ARMOR, m == null ? 0 : m.grows(), add); // coming off, it shrinks bit by bit
        Fx.modify(p, Attributes.STEP_HEIGHT, ARMOR, titan ? 0.9 : 0, add);
        Fx.modify(p, Attributes.ENTITY_INTERACTION_RANGE, ARMOR, titan ? 3 : 0, add);
        Fx.modify(p, Attributes.BLOCK_INTERACTION_RANGE, ARMOR, titan ? 3 : 0, add);
        Fx.modify(p, Attributes.MOVEMENT_SPEED, ARMOR, m == MechMode.STORM ? 0.35 : m == MechMode.SKYHAWK ? 0.25 : m == MechMode.PHANTOM || m == MechMode.RONIN ? 0.2 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        Fx.modify(p, Attributes.WATER_MOVEMENT_EFFICIENCY, ARMOR, m == MechMode.LEVIATHAN ? 1 : 0, add);
        Fx.modify(p, Attributes.BLOCK_BREAK_SPEED, ARMOR, m == MechMode.EXCAVATOR ? 1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    /** Which one you're in, or null. */
    static MechMode in(ServerPlayer p) { return Loadout.of(p).armored() ? ((MechItem) Loadout.of(p).own(GearSlot.SUIT).getItem()).mode : null; }

    /** What suits do about getting hit. */
    static void hurt(ServerPlayer p, net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        MechMode m = in(p);
        if (m == null) return;
        var by = e.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity l && l != p ? l : null;
        switch (m) {
            case STORM, THUNDER -> { if (e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_LIGHTNING)) e.setCanceled(true); }
            case MAGMA -> { if (by != null && e.getSource().getDirectEntity() == by) by.igniteForSeconds(4); }
            case CRYSTAL -> { if (by != null && !e.getSource().is(net.minecraft.world.damagesource.DamageTypes.THORNS)) by.hurt(p.damageSources().thorns(p), Math.min(10, e.getAmount() * 0.4f)); }
            default -> {}
        }
    }

    /** Suited down. False if that wasn't a mechanical suit. */
    static boolean off(ServerPlayer p) {
        armor(p, false);
        ItemStack was = IN.remove(p.getUUID());
        if (was == null || !(was.getItem() instanceof MechItem m)) return false;
        if (m.mode == MechMode.BONES) BoneAbilities.off(p);
        PowerServer.cushion(p, 60);
        if (!p.isAlive()) return true;
        if (m.mode == MechMode.SENTRY) {
            Fx.sound(p, SoundEvents.PISTON_CONTRACT, 0.8f, 0.8f);
            MechEntity.stepOut(p, was);
        } else down(p, was, p.level().getGameTime());
        return true;
    }

    public static void forget(ServerPlayer p) {
        IN.remove(p.getUUID());
        WALKED.remove(p.getUUID());
        MechEntity out = OUT.remove(p.getUUID());
        if (out != null) out.discard();
    }

    /** That one isn't waiting for you any more. */
    public static void gone(UUID who, MechEntity e) { OUT.remove(who, e); }
}
