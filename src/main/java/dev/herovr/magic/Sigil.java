package dev.herovr.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Base64;
import java.util.List;

/** A pattern of your own and the one to three spells it casts. shape: see Pattern.pack. An empty name means one made from the spells'. */
public record Sigil(String name, List<ResourceLocation> spells, byte[] shape) {
    public static final int MAX_SPELLS = 3, MAX_NAME = 24;

    public static final Codec<Sigil> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.optionalFieldOf("name", "").forGetter(Sigil::name),
        ResourceLocation.CODEC.listOf().fieldOf("spells").forGetter(Sigil::spells),
        Codec.STRING.xmap(s -> Base64.getDecoder().decode(s), b -> Base64.getEncoder().encodeToString(b)).fieldOf("shape").forGetter(Sigil::shape)).apply(i, Sigil::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Sigil> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(MAX_NAME), Sigil::name, ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SPELLS)), Sigil::spells,
        ByteBufCodecs.byteArray(Pattern.PACKED), Sigil::shape, Sigil::new);

    /** Spells from a mod that's gone are left out. */
    public List<Spell> parts() { return spells.stream().map(Spells::get).filter(java.util.Objects::nonNull).toList(); }

    public static Component name(String own, List<Spell> parts) {
        if (!own.isBlank()) return Component.literal(own);
        if (parts.isEmpty()) return Component.literal("?");
        if (parts.size() == 1) return parts.get(0).displayName();
        var out = Component.empty();
        for (int i = 0; i < parts.size(); i++) out.append(i == 0 ? "" : " ").append(parts.get(i).word(i == parts.size() - 1));
        return out;
    }

    /** The longest of them, and half of each other one. */
    public static int cooldown(List<Spell> parts) {
        int sum = 0, most = 0;
        for (Spell s : parts) { sum += s.cooldown(); most = Math.max(most, s.cooldown()); }
        return most + (sum - most) / 2;
    }
}
