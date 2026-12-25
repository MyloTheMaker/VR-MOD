package dev.herovr.suit;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** A mechanical suit on its way onto or off someone. (All the way on is just being suited up, see Loadout.) start: game time. */
public record MechState(int phase, long start, ItemStack stack) {
    public static final int NONE = 0, UP = 1, DOWN = 2;
    public static final MechState OFF = new MechState(NONE, 0, ItemStack.EMPTY);

    public static final StreamCodec<RegistryFriendlyByteBuf, MechState> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, MechState::phase, ByteBufCodecs.VAR_LONG, MechState::start, ItemStack.OPTIONAL_STREAM_CODEC, MechState::stack, MechState::new);

    /** How far along the way on this is, in ticks, age ticks after it started. */
    public float time(float age) {
        if (!(stack.getItem() instanceof MechItem m)) return 0;
        return phase == UP ? Math.min(age, m.mode.total) : m.mode.total * (1 - Math.clamp(age / m.mode.downTotal(), 0f, 1f));
    }
}
