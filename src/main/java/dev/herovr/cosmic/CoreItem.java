package dev.herovr.cosmic;

import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A star core. Use it: it goes into something you wear. In VR you can also just push it into the device. */
public class CoreItem extends Item {
    public final Core core;

    public CoreItem(Properties p, Core core) { super(p); this.core = core; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            for (GearSlot s : GearSlot.values()) if (set(p, held, s)) return InteractionResultHolder.consume(held);
            p.displayClientMessage(Component.translatable("message.herovr.no_socket"), true);
            return InteractionResultHolder.fail(held);
        }
        return InteractionResultHolder.sidedSuccess(held, true);
    }

    /** From this stack into the device worn there, if it has room. */
    public static boolean set(ServerPlayer p, ItemStack held, GearSlot slot) {
        Loadout l = Loadout.of(p);
        ItemStack worn = l.own(slot).copy();
        if (!(held.getItem() instanceof CoreItem c) || !CoreDevice.add(worn, c.core)) return false;
        held.shrink(1); // cores are one of a kind, in creative too
        Loadout.set(p, l.withGear(slot, worn));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.END_PORTAL_FRAME_FILL, p.getSoundSource(), 1f, 1.2f);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, p.getSoundSource(), 1f, 0.8f + c.core.ordinal() * 0.12f);
        dev.herovr.net.Net.buzz(p, 2, 0.3f, 0.8f);
        dev.herovr.gear.Awards.give(p, "core");
        if (CoreDevice.worn(p).size() == Core.values().length) dev.herovr.gear.Awards.give(p, "all_cores");
        return true;
    }

    @Override public boolean isFoil(ItemStack s) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        for (var a : core.powers()) tip.add(Component.literal("- ").append(a.displayName()).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.herovr.core").withStyle(ChatFormatting.GRAY));
    }
}
