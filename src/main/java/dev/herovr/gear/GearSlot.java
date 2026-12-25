package dev.herovr.gear;

import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/**
 * Where gear can be worn. To add a slot, add a line here (at the END: saves store slots in this order) and an entry
 * "slot.herovr.name" in the language file. The gear screen, saving and syncing pick it up by themselves.
 */
public enum GearSlot {
    HEAD(Type.HEAD, null),
    BACK(Type.BACK, null),
    BELT(Type.BELT, null),
    LEFT_WRIST(Type.WRIST, Side.LEFT),
    RIGHT_WRIST(Type.WRIST, Side.RIGHT),
    TOME(Type.TOME, null),
    SUIT(Type.SUIT, null);

    public enum Type { HEAD, BACK, BELT, WRIST, TOME, SUIT }

    public final Type type;
    @Nullable public final Side side;

    GearSlot(Type type, @Nullable Side side) {
        this.type = type;
        this.side = side;
    }

    public static GearSlot wrist(Side side) { return side == Side.LEFT ? LEFT_WRIST : RIGHT_WRIST; }

    public Component label() { return Component.translatable("slot.herovr." + name().toLowerCase(java.util.Locale.ROOT)); }
}
