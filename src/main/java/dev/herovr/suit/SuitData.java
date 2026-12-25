package dev.herovr.suit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.herovr.gear.GearSlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

/**
 * What a super suit is made of.
 *
 * @param gear     the gear merged into it, by gear slot
 * @param name     what you're called while suited up ("" = your own name)
 * @param skin     how you look, see {@link SuitSkins} ("" = your own skin)
 * @param showGear whether the gear is drawn on the suit
 */
public record SuitData(ItemContainerContents gear, String name, String skin, boolean showGear) {
    public static final SuitData EMPTY = new SuitData(ItemContainerContents.EMPTY, "", "", true);
    /** Everything but the suit slot itself can be merged into a suit. */
    public static final List<GearSlot> SLOTS = java.util.Arrays.stream(GearSlot.values()).filter(s -> s != GearSlot.SUIT).toList();

    public static final Codec<SuitData> CODEC = RecordCodecBuilder.create(i -> i.group(
        ItemContainerContents.CODEC.optionalFieldOf("gear", ItemContainerContents.EMPTY).forGetter(SuitData::gear),
        Codec.STRING.optionalFieldOf("name", "").forGetter(SuitData::name),
        Codec.STRING.optionalFieldOf("skin", "").forGetter(SuitData::skin),
        Codec.BOOL.optionalFieldOf("show_gear", true).forGetter(SuitData::showGear)).apply(i, SuitData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SuitData> STREAM_CODEC = StreamCodec.composite(
        ItemContainerContents.STREAM_CODEC, SuitData::gear, ByteBufCodecs.STRING_UTF8, SuitData::name,
        ByteBufCodecs.STRING_UTF8, SuitData::skin, ByteBufCodecs.BOOL, SuitData::showGear, SuitData::new);

    /** A copy of what's merged in for a slot. */
    public ItemStack stack(GearSlot slot) {
        int i = SLOTS.indexOf(slot);
        return i >= 0 && i < gear.getSlots() ? gear.getStackInSlot(i) : ItemStack.EMPTY;
    }

    /** stacks: one for each of {@link #SLOTS}. */
    public SuitData withGear(List<ItemStack> stacks) { return new SuitData(ItemContainerContents.fromItems(new ArrayList<>(stacks)), name, skin, showGear); }
    public SuitData withName(String v) { return new SuitData(gear, v, skin, showGear); }
    public SuitData withSkin(String v) { return new SuitData(gear, name, v, showGear); }
    public SuitData withShowGear(boolean v) { return new SuitData(gear, name, skin, v); }
}
