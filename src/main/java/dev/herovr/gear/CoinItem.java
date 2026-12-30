package dev.herovr.gear;

import dev.herovr.ability.HeroMeter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Spent the moment you have it: each heals half a heart and fills the hero meter a bit. */
public class CoinItem extends Item {
    public CoinItem(Properties p) { super(p); }

    @Override
    public void inventoryTick(ItemStack s, Level l, Entity e, int slot, boolean selected) {
        if (!(e instanceof ServerPlayer p) || s.isEmpty()) return;
        p.heal(s.getCount());
        HeroMeter.add(p, 3 * s.getCount());
        for (int i = 0; i < 2; i++) l.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.5f, i == 0 ? 1.5f : 2f);
        s.setCount(0);
    }
}
