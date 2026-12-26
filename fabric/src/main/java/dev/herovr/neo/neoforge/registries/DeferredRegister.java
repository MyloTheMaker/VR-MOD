package dev.herovr.neo.neoforge.registries;

import dev.herovr.neo.bus.api.IEventBus;
import dev.herovr.neo.neoforge.attachment.AttachmentType;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Collects entries; {@link #register(IEventBus)} puts them into the game's registry right there. */
public class DeferredRegister<R> {
    private final ResourceKey<? extends Registry<R>> registry;
    final String mod;
    private final Map<ResourceLocation, DeferredHolder<R, ? extends R>> all = new LinkedHashMap<>();

    DeferredRegister(ResourceKey<? extends Registry<R>> registry, String mod) { this.registry = registry; this.mod = mod; }

    public static <R> DeferredRegister<R> create(ResourceKey<? extends Registry<R>> registry, String mod) { return new DeferredRegister<>(registry, mod); }
    public static Items createItems(String mod) { return new Items(mod); }
    public static Blocks createBlocks(String mod) { return new Blocks(mod); }
    public static DataComponents createDataComponents(ResourceKey<Registry<DataComponentType<?>>> registry, String mod) { return new DataComponents(registry, mod); }

    ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(mod, name); }
    <H extends DeferredHolder<R, ? extends R>> H add(H h) { all.put(h.getId(), h); return h; }

    public <T extends R> DeferredHolder<R, T> register(String name, Supplier<? extends T> make) { return add(new DeferredHolder<>(id(name), make)); }
    public Collection<DeferredHolder<R, ? extends R>> getEntries() { return Collections.unmodifiableCollection(all.values()); }

    @SuppressWarnings("unchecked")
    public void register(IEventBus bus) {
        for (var h : all.values()) {
            R made = h.create();
            if (made instanceof AttachmentType<?> a) a.register(h.getId());
            else Registry.register((Registry<R>) BuiltInRegistries.REGISTRY.get(registry.location()), h.getId(), made);
        }
    }

    public static final class Items extends DeferredRegister<Item> {
        Items(String mod) { super(Registries.ITEM, mod); }
        public <T extends Item> DeferredItem<T> registerItem(String name, Function<Item.Properties, ? extends T> make) { return add(new DeferredItem<T>(id(name), () -> make.apply(new Item.Properties()))); }
        public DeferredItem<Item> registerSimpleItem(String name) { return registerItem(name, Item::new); }
        public DeferredItem<BlockItem> registerSimpleBlockItem(DeferredBlock<?> b) { return add(new DeferredItem<BlockItem>(b.getId(), () -> new BlockItem(b.get(), new Item.Properties()))); }
    }

    public static final class Blocks extends DeferredRegister<Block> {
        Blocks(String mod) { super(Registries.BLOCK, mod); }
        public <T extends Block> DeferredBlock<T> registerBlock(String name, Function<BlockBehaviour.Properties, ? extends T> make, BlockBehaviour.Properties props) { return add(new DeferredBlock<T>(id(name), () -> make.apply(props))); }
    }

    public static final class DataComponents extends DeferredRegister<DataComponentType<?>> {
        DataComponents(ResourceKey<Registry<DataComponentType<?>>> registry, String mod) { super(registry, mod); }
        public <D> DeferredHolder<DataComponentType<?>, DataComponentType<D>> registerComponentType(String name, UnaryOperator<DataComponentType.Builder<D>> make) {
            return register(name, () -> make.apply(DataComponentType.builder()).build());
        }
    }
}
