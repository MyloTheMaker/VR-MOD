package dev.herovr.neo.neoforge.common.crafting;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import java.util.Arrays;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/** So many of something: {"item" or "tag": ..., "count": ...} */
public record SizedIngredient(Ingredient ingredient, int count) {
    public static final Codec<SizedIngredient> FLAT_CODEC = Codec.of(new Encoder<>() {
        @Override public <T> DataResult<T> encode(SizedIngredient s, DynamicOps<T> ops, T prefix) {
            return Ingredient.CODEC_NONEMPTY.encode(s.ingredient, ops, prefix).flatMap(t -> ops.mergeToMap(t, ops.createString("count"), ops.createInt(s.count)));
        }
    }, new Decoder<>() {
        @Override public <T> DataResult<Pair<SizedIngredient, T>> decode(DynamicOps<T> ops, T in) {
            int count = ops.get(in, "count").flatMap(ops::getNumberValue).result().map(Number::intValue).orElse(1);
            if (count < 1) return DataResult.error(() -> "Count has to be at least 1");
            return Ingredient.CODEC_NONEMPTY.parse(ops, in).map(i -> Pair.of(new SizedIngredient(i, count), ops.empty()));
        }
    });
    public static final StreamCodec<RegistryFriendlyByteBuf, SizedIngredient> STREAM_CODEC = StreamCodec.composite(
        Ingredient.CONTENTS_STREAM_CODEC, SizedIngredient::ingredient, ByteBufCodecs.VAR_INT, SizedIngredient::count, SizedIngredient::new);

    public ItemStack[] getItems() { return Arrays.stream(ingredient.getItems()).map(s -> s.copyWithCount(count)).toArray(ItemStack[]::new); }
}
