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

    public MechItem(Properties props, MechMode mode, GearColors look) {
        super(props, look, Abilities.SUIT_UP, Abilities.CHEST_BEAM, Abilities.FACEPLATE);
        this.mode = mode;
    }

    /** Its skin: the one picked on the Suits page, or the plating it's made with. */
    public static String skin(ItemStack stack) {
        String s = data(stack).skin();
        return s.isEmpty() && stack.getItem() instanceof MechItem m ? m.plating() : s;
    }

    public String plating() {
        return "herovr:" + switch (mode) { case SENTRY -> "vanguard"; case CASE -> "courier"; case PARTS -> "scatter"; case NANO -> "swarm"; };
    }

    private static final Map<GearColors, Map<GearSlot, ItemStack>> HARDWARE = new HashMap<>();

    /** What the suit has built in there, in the suit's colors. Don't change what you get. */
    public static ItemStack hardware(ItemStack suit, GearSlot slot) {
        Item item = switch (slot) {
            case HEAD -> ModContent.TACTICAL_VISOR.get();
            case BACK -> ModContent.JET_PACK.get();
            case LEFT_WRIST, RIGHT_WRIST -> ModContent.REPULSOR.get();
            default -> null;
        };
        if (item == null) return ItemStack.EMPTY;
        GearColors c = colors(suit);
        synchronized (HARDWARE) {
            if (HARDWARE.size() > 200) HARDWARE.clear();
            return HARDWARE.computeIfAbsent(c, k -> new HashMap<>()).computeIfAbsent(slot, k -> {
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
        tip.add(Component.translatable("tooltip.herovr.mech").withStyle(ChatFormatting.DARK_AQUA));
    }
}
