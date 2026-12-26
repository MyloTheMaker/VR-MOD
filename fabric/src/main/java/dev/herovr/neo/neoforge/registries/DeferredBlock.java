package dev.herovr.neo.neoforge.registries;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

public final class DeferredBlock<T extends Block> extends DeferredHolder<Block, T> implements ItemLike {
    DeferredBlock(ResourceLocation id, Supplier<? extends T> make) { super(id, make); }
    @Override public Item asItem() { return get().asItem(); }
}
