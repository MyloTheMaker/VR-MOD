package dev.herovr.symbiote;

import dev.herovr.ability.SymbioteAbilities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Living slime in a jar. On a creature: it fights for you. On yourself: twenty wild seconds. At the bench: suits. */
public class SampleItem extends Item {
    public SampleItem(Properties p) { super(p); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity to, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!SymbioteAbilities.give(p, to, 20 * 90)) return InteractionResult.FAIL;
        player.getItemInHand(hand).consume(1, player);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            SymbioteAbilities.rush(p);
            held.consume(1, player);
            player.getCooldowns().addCooldown(this, 500);
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        for (int i = 1; i <= 3; i++) tip.add(Component.translatable("item.herovr.symbiote_sample.tip" + i).withStyle(ChatFormatting.GRAY));
    }
}
