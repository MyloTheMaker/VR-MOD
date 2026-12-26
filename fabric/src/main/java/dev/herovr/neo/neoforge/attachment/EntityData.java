package dev.herovr.neo.neoforge.attachment;

import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** What NeoForge adds to every entity. fabric.mod.json tells the compiler, EntityMixin the game. */
public interface EntityData {
    private Entity me() { return (Entity) (Object) this; }
    default <T> T getData(Supplier<AttachmentType<T>> t) { return t.get().get(me()); }
    default <T> T getExistingDataOrNull(Supplier<AttachmentType<T>> t) { return hasData(t) ? getData(t) : null; }
    default <T> void setData(Supplier<AttachmentType<T>> t, T value) { t.get().set(me(), value); }
    default boolean hasData(Supplier<? extends AttachmentType<?>> t) { return t.get().has(me()); }
    default void removeData(Supplier<? extends AttachmentType<?>> t) { t.get().set(me(), null); }
    /** Saved with the entity. */
    default CompoundTag getPersistentData() { return ((AttachmentTarget) me()).getAttachedOrCreate(Saved.TAG, CompoundTag::new); }

    final class Saved {
        private Saved() {}
        static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<CompoundTag> TAG = AttachmentRegistry.<CompoundTag>builder().persistent(CompoundTag.CODEC).buildAndRegister(ResourceLocation.fromNamespaceAndPath("herovr", "data"));
        /** Before any world loads. */
        public static void init() {}
    }
}
