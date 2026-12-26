package dev.herovr.neo.neoforge.registries;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

public class DeferredHolder<R, T extends R> implements Supplier<T> {
    private final ResourceLocation id;
    private Supplier<? extends T> make;
    private T value;
    DeferredHolder(ResourceLocation id, Supplier<? extends T> make) { this.id = id; this.make = make; }
    T create() { value = make.get(); make = null; return value; }
    public ResourceLocation getId() { return id; }
    @Override public T get() { if (value == null) throw new IllegalStateException(id + " isn't registered yet"); return value; }
    public T value() { return get(); }
}
