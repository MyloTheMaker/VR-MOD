package dev.herovr.neo.neoforge.registries;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public final class DeferredItem<T extends Item> extends DeferredHolder<Item, T> implements ItemLike {
    DeferredItem(ResourceLocation id, Supplier<? extends T> make) { super(id, make); }
    @Override public Item asItem() { return get(); }
    public ItemStack toStack() { return new ItemStack(get()); }
    public ItemStack toStack(int n) { return new ItemStack(get(), n); }
}
