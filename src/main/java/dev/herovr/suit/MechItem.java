package dev.herovr.suit;

import dev.herovr.ability.Abilities;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A mechanical suit. It goes in the Suit slot and is named, skinned and filled like any super suit, but it's armor with
 * its own hardware, and it has to get to you first: see {@link MechMode} and ability/Mechs.
 */
public class MechItem extends SuitItem {
    public final MechMode mode;

    public MechItem(Properties props, MechMode mode, GearColors look, dev.herovr.ability.Ability... special) {
        super(props, look, all(special, mode));
        this.mode = mode;
    }

    private static dev.herovr.ability.Ability[] all(dev.herovr.ability.Ability[] special, MechMode mode) {
        var out = new java.util.ArrayList<>(List.of(Abilities.SUIT_UP));
        out.addAll(List.of(special));
        if (mode != MechMode.THUNDER) out.add(Abilities.FACEPLATE); // that one has none
        return out.toArray(dev.herovr.ability.Ability[]::new);
    }

    /** Its skin: the one picked on the Suits page, or the plating it's made with. */
    public static String skin(ItemStack stack) {
        String s = data(stack).skin();
        return s.isEmpty() && stack.getItem() instanceof MechItem m ? m.plating() : s;
    }

    public String plating() {
        return "herovr:" + switch (mode) { case SENTRY -> "vanguard"; case CASE -> "courier"; case PARTS -> "scatter"; case NANO -> "swarm";
            default -> mode.name().toLowerCase(java.util.Locale.ROOT); };
    }

    private record ItemColors(Item item, GearColors colors) {}
    private static final Map<ItemColors, ItemStack> HARDWARE = new HashMap<>();

    /** What the suit has built in there, in the suit's colors. Don't change what you get. */
    public static ItemStack hardware(ItemStack suit, GearSlot slot) {
        if (!(suit.getItem() instanceof MechItem m)) return ItemStack.EMPTY;
        boolean wrist = slot == GearSlot.LEFT_WRIST || slot == GearSlot.RIGHT_WRIST;
        Item item = !wrist && slot != GearSlot.HEAD && slot != GearSlot.BACK ? null : switch (m.mode) {
            case BONES -> wrist ? ModContent.BEAST_CLAWS.get() : null;
            case THUNDER -> null; // the hammer is all it needs
            case SYMBIOTE, HIVE -> wrist ? ModContent.WEB_SHOOTER.get() : null;
            case RAMPAGE -> wrist ? ModContent.BEAST_CLAWS.get() : null;
            case BLIGHT -> wrist ? ModContent.VENOM_GAUNTLET.get() : null;
            case BRUTE -> wrist ? ModContent.BRACERS.get() : null;
            case REMEDY -> wrist ? ModContent.LIGHT_RING.get() : null;
            case PHANTOM -> wrist ? ModContent.NINJA_BRACER.get() : slot == GearSlot.HEAD ? ModContent.DUSK_HOOD.get() : null;
            case MAGMA -> wrist ? ModContent.FLAME_GAUNTLET.get() : slot == GearSlot.HEAD ? ModContent.EMBER_MASK.get() : ModContent.JET_PACK.get();
            case STORM -> wrist ? ModContent.SHOCK_GAUNTLET.get() : slot == GearSlot.HEAD ? ModContent.VOLT_GOGGLES.get() : ModContent.STORM_CAPE.get();
            case CRYSTAL -> wrist ? ModContent.BARRIER_GAUNTLET.get() : slot == GearSlot.HEAD ? ModContent.TACTICAL_VISOR.get() : ModContent.COMET_MANTLE.get();
            case WEAVER -> wrist ? ModContent.WEB_SHOOTER.get() : slot == GearSlot.HEAD ? ModContent.MASK.get() : ModContent.HELPER_ARMS.get();
            case RONIN -> wrist ? ModContent.PHOTON_BRACER.get() : slot == GearSlot.HEAD ? ModContent.TACTICAL_VISOR.get() : ModContent.JUMP_PACK.get();
            case LEVIATHAN -> wrist ? ModContent.TIDE_GAUNTLET.get() : slot == GearSlot.HEAD ? ModContent.TIDE_MASK.get() : ModContent.JET_PACK.get();
            case EXCAVATOR -> wrist ? ModContent.DRILL_GAUNTLET.get() : slot == GearSlot.HEAD ? ModContent.TACTICAL_VISOR.get() : ModContent.JUMP_PACK.get();
            case RAILGUN -> wrist ? ModContent.GRAVITY_GLOVE.get() : slot == GearSlot.HEAD ? ModContent.TACTICAL_VISOR.get() : ModContent.JET_PACK.get();
            case CLOCKWORK -> wrist ? ModContent.CHRONO_GAUNTLET.get() : slot == GearSlot.HEAD ? ModContent.TACTICAL_VISOR.get() : ModContent.JUMP_PACK.get();
            default -> wrist ? ModContent.REPULSOR.get() : slot == GearSlot.HEAD ? ModContent.TACTICAL_VISOR.get() : ModContent.JET_PACK.get();
        };
        if (item == null) return ItemStack.EMPTY;
        GearColors c = colors(suit);
        synchronized (HARDWARE) {
            if (HARDWARE.size() > 200) HARDWARE.clear();
            return HARDWARE.computeIfAbsent(new ItemColors(item, c), k -> {
                ItemStack s = new ItemStack(item);
                s.set(ModContent.COLORS.get(), c);
                return s;
            });
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".how").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, ctx, tip, flag);
        tip.add(Component.translatable(getDescriptionId() + ".has").withStyle(ChatFormatting.DARK_AQUA));
    }
}
