package dev.herovr.gear;

import dev.herovr.ability.Ability;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Something you wear in a gear slot. It gives its wearer a list of abilities; the abilities do the work. */
public class GearItem extends Item {
    public final GearSlot.Type type;
    public final List<Ability> abilities;

    public GearItem(Properties props, GearSlot.Type type, Ability... abilities) {
        super(props.stacksTo(1));
        this.type = type;
        this.abilities = List.of(abilities);
    }

    /** Right-click (or trigger in VR) puts it on; whatever was in the slot comes back to your hand. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
        Loadout l = Loadout.of(sp);
        GearSlot slot = pickSlot(sp, l, hand);
        ItemStack old = l.gear(slot).copy();
        ItemStack one = held.copyWithCount(1);
        Loadout.set(sp, l.withGear(slot, one));
        level.playSound(null, sp.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
        return InteractionResultHolder.success(old);
    }

    private GearSlot pickSlot(ServerPlayer p, Loadout l, InteractionHand hand) {
        if (type == GearSlot.Type.WRIST) {
            Side side = dev.herovr.vr.VR.sideOf(p, hand);
            GearSlot mine = GearSlot.wrist(side), other = GearSlot.wrist(side.opposite());
            return !l.gear(mine).isEmpty() && l.gear(other).isEmpty() ? other : mine;
        }
        for (GearSlot s : GearSlot.values()) if (s.type == type) return s;
        throw new IllegalStateException("No slot for " + type);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.herovr.type." + type.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        for (Ability a : abilities) tip.add(Component.literal("- ").append(a.displayName()).withStyle(ChatFormatting.AQUA));
    }
}
