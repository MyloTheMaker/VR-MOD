package dev.herovr.norse;

import dev.herovr.ability.Ability;
import dev.herovr.ability.Hammer;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.vr.VR;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Mjölnir. Only someone tagged "worthy" can hold it; see ability/Hammer. */
public class HammerItem extends GearItem {
    public HammerItem(Properties p, GearColors look, Ability... abilities) { super(p, GearSlot.Type.WRIST, look, abilities); }

    @Override public boolean onlyOne() { return true; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(held, true);
        if (!Hammer.worthy(p) || !Hammer.lift(p, held, VR.sideOf(p, hand))) return InteractionResultHolder.fail(held);
        return InteractionResultHolder.success(ItemStack.EMPTY);
    }

    /** Too heavy for anyone else to carry around. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
        if (e instanceof ServerPlayer p && p.tickCount % 10 == 0 && !p.isCreative() && !p.isSpectator() && !Hammer.worthy(p)) {
            ItemStack it = stack.copyWithCount(1);
            stack.shrink(1);
            Hammer.layDown(p.serverLevel(), p.position().add(0, 0.5, 0), it);
            Hammer.heavy(p);
        }
    }
}
