package dev.herovr.suit;

import dev.herovr.ability.Abilities;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A whole set of gear in one, with a name and a look. While you're suited up, its gear counts as worn (see Loadout.gear). */
public class SuitItem extends GearItem {
    protected SuitItem(Properties props, GearColors look, dev.herovr.ability.Ability... abilities) { super(props, GearSlot.Type.SUIT, look, abilities); }

    public SuitItem(Properties props) { super(props, GearSlot.Type.SUIT, new GearColors(0x2F6F9F, 0x1D2733, 0x7FE9FF), Abilities.SUIT_UP); }

    public static SuitData data(ItemStack stack) { return stack.getOrDefault(ModContent.SUIT_DATA.get(), SuitData.EMPTY); }

    @Override
    public Component getName(ItemStack stack) {
        String name = data(stack).name();
        return name.isBlank() ? super.getName(stack) : Component.translatable("item.herovr.super_suit.named", name);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tip, flag);
        boolean any = false;
        for (GearSlot s : SuitData.SLOTS) {
            ItemStack g = data(stack).stack(s);
            if (g.isEmpty()) continue;
            if (!any) tip.add(Component.translatable("tooltip.herovr.suit_has").withStyle(ChatFormatting.GRAY));
            any = true;
            tip.add(Component.literal("  ").append(g.getHoverName()).withStyle(ChatFormatting.GOLD));
        }
        if (!any) tip.add(Component.translatable("tooltip.herovr.suit_empty").withStyle(ChatFormatting.GRAY));
    }
}
