package dev.herovr.magic;

import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** A spell: the pattern that casts it, how long until you can cast it again, and what it does. */
public record Spell(ResourceLocation id, Pattern pattern, int cooldown, Effect effect) {
    public interface Effect {
        /** Returns false if it fizzled (no target, say), so it doesn't use up the cooldown. */
        boolean cast(ServerPlayer p, Side side, Aim aim);
    }

    public Component displayName() { return Component.translatable("spell." + id.getNamespace() + "." + id.getPath()); }
    public Component description() { return Component.translatable("spell." + id.getNamespace() + "." + id.getPath() + ".desc"); }
}
