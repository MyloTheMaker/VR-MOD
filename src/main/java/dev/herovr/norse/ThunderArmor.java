package dev.herovr.norse;

import dev.herovr.ability.Ability;
import dev.herovr.gear.GearColors;
import dev.herovr.suit.MechItem;
import dev.herovr.suit.MechMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The armor that comes with the hammer. It only exists while you wear it. */
public class ThunderArmor extends MechItem {
    public ThunderArmor(Properties p, GearColors look, Ability... special) { super(p, MechMode.THUNDER, look, special); }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) { if (!level.isClientSide) stack.setCount(0); }
}
