package dev.herovr.cosmic;

import com.mojang.serialization.Codec;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.gear.ModContent;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/**
 * The seven star cores: what is left of seven stars. On their own they only glow; in a {@link CoreDevice} each one gives
 * two powers. A new one is a line here, its two powers in CoreAbilities, and an item in ModContent.
 */
public enum Core implements StringRepresentable {
    TETHER(0x2FE0B4, () -> List.of(Abilities.TETHER_STEP, Abilities.TETHER_ORBIT)),
    ECHO(0xE88A3C, () -> List.of(Abilities.ECHO_STRIKE, Abilities.ECHO_FIELD)),
    MIRAGE(0xFF8AC8, () -> List.of(Abilities.MIRAGE_SWAP, Abilities.MIRAGE_MORPH)),
    FORGE(0xFFD24A, () -> List.of(Abilities.FORGE_BEAM, Abilities.FORGE_SHATTER)),
    DREAM(0x7A7CFF, () -> List.of(Abilities.DREAM_SLEEP, Abilities.DREAM_FRIGHT)),
    BLOOM(0x9CE84A, () -> List.of(Abilities.BLOOM_BURST, Abilities.BLOOM_DRAIN)),
    NOVA(0xF4F8FF, () -> List.of(Abilities.NOVA_ORB, Abilities.NOVA_HALO));

    public static final Codec<Core> CODEC = StringRepresentable.fromEnum(Core::values);
    public static final StreamCodec<ByteBuf, Core> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], Core::ordinal);

    public final int color;
    private final Supplier<List<Ability>> powers;

    Core(int color, Supplier<List<Ability>> powers) { this.color = color; this.powers = powers; }

    public List<Ability> powers() { return powers.get(); }
    public ItemStack item() { return ModContent.CORES_ITEMS.get(this).toStack(); }
    @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** What's set into this. */
    public static List<Core> in(ItemStack stack) { return stack.getOrDefault(ModContent.CORES.get(), List.of()); }
}
