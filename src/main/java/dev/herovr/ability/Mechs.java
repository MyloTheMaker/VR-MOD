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
        Net.acted(p, Side.RIGHT, switch (mode) { case SENTRY -> Abilities.MECH_SENTRY; case CASE -> Abilities.MECH_CASE; case PARTS -> Abilities.MECH_PARTS; case NANO -> Abilities.MECH_NANO; }, true);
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
            if (n + 1 < mode.total) return true;
            set(p, MechState.OFF);
            Loadout l = Loadout.of(p).withOn(Abilities.SUIT_UP, true);
            if (l.builtIn(GearSlot.HEAD)) l = l.withOn(Abilities.VISOR_HUD, true); // the display comes on with the helmet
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
            if (age < all) return true;
            set(p, MechState.OFF);
            if (mode == MechMode.SENTRY) MechEntity.stepOut(p, stack);
            return false;
        });
    }

    /** The sounds and sparks of one tick. */
    private static void noise(ServerPlayer p, MechMode mode, int t, int glow, boolean up) {
        double h = p.getBbHeight();
        if (mode == MechMode.NANO) {
            if (t % 3 == 0) Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.7f + 1.2f * t / mode.total);
            if (t % 5 == 0) Fx.sound(p, SoundEvents.CHAIN_PLACE, 0.35f, 1.9f);
            if (t % 2 == 0) Fx.puff(p, Fx.dust(glow, 0.5f), p.position().add(0, h * 0.65, 0), 2, 0.25 + 0.3 * t / mode.total, 0);
            if (t % 8 == 0) Net.buzz(p, 2, 0.08f, 0.25f);
            return;
        }
        if (mode == MechMode.CASE && t == 5) Fx.sound(p, SoundEvents.IRON_DOOR_OPEN, 0.6f, 1.6f);
        if (mode == MechMode.SENTRY) { if (t == mode.total - 3) clank(p, 0.6, 1.0f, 2); return; }
        for (MechMode.Piece q : MechMode.Piece.values()) {
            if (mode.locks(q) != t) continue;
            boolean big = q == MechMode.Piece.CHEST || q == MechMode.Piece.HELMET;
            double y = switch (q.part) { case HEAD -> 0.9; case BODY -> 0.65; case ARM_L, ARM_R -> 0.6; default -> q.name().startsWith("BOOT") ? 0.1 : 0.35; };
            clank(p, y, (up ? 1.15f : 0.9f) + 0.04f * q.ordinal() - (big ? 0.2f : 0), q.part == MechMode.Part.ARM_L ? 0 : q.part == MechMode.Part.ARM_R ? 1 : 2);
        }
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
    }

    static void tick(ServerPlayer p) {
        ItemStack now = Loadout.of(p).own(GearSlot.SUIT);
        if (!(now.getItem() instanceof MechItem)) return;
        if (!ItemStack.matches(IN.getOrDefault(p.getUUID(), ItemStack.EMPTY), now)) IN.put(p.getUUID(), now.copy());
        armor(p, true);
        PowerServer.cushion(p, 10); // it takes the landing
    }

    private static void armor(ServerPlayer p, boolean on) {
        Fx.modify(p, Attributes.ARMOR, ARMOR, on ? 16 : 0, AttributeModifier.Operation.ADD_VALUE);
        Fx.modify(p, Attributes.ARMOR_TOUGHNESS, ARMOR, on ? 8 : 0, AttributeModifier.Operation.ADD_VALUE);
        Fx.modify(p, Attributes.KNOCKBACK_RESISTANCE, ARMOR, on ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        Fx.modify(p, Attributes.ATTACK_DAMAGE, ARMOR, on ? 4 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    /** Suited down. False if that wasn't a mechanical suit. */
    static boolean off(ServerPlayer p) {
        armor(p, false);
        ItemStack was = IN.remove(p.getUUID());
        if (was == null || !(was.getItem() instanceof MechItem m)) return false;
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
        MechEntity out = OUT.remove(p.getUUID());
        if (out != null) out.discard();
    }

    /** That one isn't waiting for you any more. */
    public static void gone(UUID who, MechEntity e) { OUT.remove(who, e); }
}
