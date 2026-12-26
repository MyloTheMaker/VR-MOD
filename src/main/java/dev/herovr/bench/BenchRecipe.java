package dev.herovr.bench;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Upgrades;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.Comparator;
import java.util.List;

/** Something the Hero's Bench makes: a list of what it costs and what you get (data/.../recipe/*.json, type herovr:hero_bench). */
public record BenchRecipe(List<SizedIngredient> cost, ItemStack result) implements Recipe<SingleRecipeInput> {
    /** All of them, in the same order on both sides: single gadgets first, then set by set. */
    public static List<RecipeHolder<BenchRecipe>> all(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModContent.BENCH_RECIPE.get()).stream().filter(r -> !Upgrades.is(r.value().result())).sorted(
            Comparator.<RecipeHolder<BenchRecipe>>comparingInt(r -> r.value().set() == null ? -1 : r.value().set().ordinal())
                .thenComparingInt(r -> r.value().set() == null ? 0 : ((dev.herovr.gear.GearItem) r.value().result().getItem()).type.ordinal())
                .thenComparing(RecipeHolder::id)).toList();
    }

    /** What turns this one into its Mk II (data/.../recipe/upgrade/*.json, the result has the component herovr:mk), or null. */
    @javax.annotation.Nullable
    public static BenchRecipe upgrade(Level level, ItemStack from) {
        if (from.isEmpty() || Upgrades.is(from)) return null;
        for (var r : level.getRecipeManager().getAllRecipesFor(ModContent.BENCH_RECIPE.get())) if (Upgrades.is(r.value().result()) && r.value().result().is(from.getItem())) return r.value();
        return null;
    }

    /** The gear set it belongs to, or null. */
    @javax.annotation.Nullable
    public dev.herovr.gear.GearSet set() { return result.getItem() instanceof dev.herovr.gear.GearItem g ? g.set() : null; }

    public static int count(Inventory inv, SizedIngredient need) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (need.ingredient().test(inv.getItem(i))) n += inv.getItem(i).getCount();
        return n;
    }

    public boolean canMake(Inventory inv) {
        if (inv.player.hasInfiniteMaterials()) return true;
        for (SizedIngredient s : cost) if (count(inv, s) < s.count()) return false;
        return true;
    }

    void pay(Inventory inv) {
        if (inv.player.hasInfiniteMaterials()) return;
        for (SizedIngredient s : cost) {
            int left = s.count();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                ItemStack st = inv.getItem(i);
                if (!s.ingredient().test(st)) continue;
                int take = Math.min(left, st.getCount());
                st.shrink(take);
                left -= take;
            }
        }
        inv.setChanged();
    }

    @Override public boolean matches(SingleRecipeInput in, Level level) { return false; }
    @Override public ItemStack assemble(SingleRecipeInput in, HolderLookup.Provider regs) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider regs) { return result; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return ModContent.BENCH_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return ModContent.BENCH_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<BenchRecipe> {
        private static final MapCodec<BenchRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            SizedIngredient.FLAT_CODEC.listOf().fieldOf("cost").forGetter(BenchRecipe::cost),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(BenchRecipe::result)).apply(i, BenchRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, BenchRecipe> STREAM = StreamCodec.composite(
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), BenchRecipe::cost, ItemStack.STREAM_CODEC, BenchRecipe::result, BenchRecipe::new);
        @Override public MapCodec<BenchRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, BenchRecipe> streamCodec() { return STREAM; }
    }
}
