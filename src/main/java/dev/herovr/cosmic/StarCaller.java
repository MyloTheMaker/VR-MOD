package dev.herovr.cosmic;

import dev.herovr.ability.CoreAbilities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Hold it up under a night sky and a star comes down, with a core you don't have yet in it. It isn't unguarded. */
public class StarCaller extends Item {
    public StarCaller(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(held, true);
        if (!level.dimensionType().natural() || !level.isNight() || !level.canSeeSky(p.blockPosition().above())) {
            p.displayClientMessage(Component.translatable("message.herovr.no_star"), true);
            return InteractionResultHolder.fail(held);
        }
        if (!CoreAbilities.star(p, 14 + p.getRandom().nextInt(8))) return InteractionResultHolder.fail(held);
        held.consume(1, p);
        p.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.consume(held);
    }

    @Override public boolean isFoil(ItemStack s) { return true; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.herovr.star_caller.tip").withStyle(ChatFormatting.GRAY));
    }
}
