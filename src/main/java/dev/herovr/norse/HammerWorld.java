package dev.herovr.norse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Where Mjölnir is. There is one: whichever lay down last. Each time it moves without being there (called from a place
 * that isn't loaded) the serial goes up, and an older one that wakes up later knows it's gone.
 */
public final class HammerWorld extends SavedData {
    public long serial;
    /** Lying here, or null. */
    @Nullable public BlockPos pos;
    public ResourceKey<Level> dim = Level.OVERWORLD;
    public ItemStack stack = ItemStack.EMPTY;
    /** Who took it last, or null while it lies around or nobody has seen it yet. */
    @Nullable public UUID holder;

    public static HammerWorld of(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(HammerWorld::new, HammerWorld::load, null), "herovr_hammer");
    }

    private static HammerWorld load(CompoundTag t, HolderLookup.Provider r) {
        HammerWorld w = new HammerWorld();
        w.serial = t.getLong("serial");
        if (t.contains("pos")) w.pos = BlockPos.of(t.getLong("pos"));
        ResourceLocation d = ResourceLocation.tryParse(t.getString("dim"));
        if (d != null && !t.getString("dim").isEmpty()) w.dim = ResourceKey.create(Registries.DIMENSION, d);
        w.stack = ItemStack.parseOptional(r, t.getCompound("stack"));
        if (t.hasUUID("holder")) w.holder = t.getUUID("holder");
        return w;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        t.putLong("serial", serial);
        if (pos != null) t.putLong("pos", pos.asLong());
        t.putString("dim", dim.location().toString());
        t.put("stack", stack.saveOptional(r));
        if (holder != null) t.putUUID("holder", holder);
        return t;
    }

    public void lies(ResourceKey<Level> d, BlockPos at, ItemStack s) {
        if (at.equals(pos) && d.equals(dim) && holder == null) return;
        dim = d;
        pos = at.immutable();
        stack = s.copy();
        holder = null;
        setDirty();
    }

    public void taken(UUID by) {
        serial++;
        pos = null;
        holder = by;
        setDirty();
    }
}
