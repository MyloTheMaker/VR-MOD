package dev.herovr.magic;

import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A spell: the pattern that casts it, how long until you can cast it again, and what it does. A sigil somebody drew
 * themselves is one too, with its own name and the spells it's made of as parts.
 */
public record Spell(ResourceLocation id, Pattern pattern, int cooldown, Effect effect, Kind kind, @Nullable Component name, List<Spell> parts) {
    /** What a spell does when it's merged with others. */
    public enum Kind {
        /** Flies there: the PLACE ones it's merged with go off where it lands. */ BOLT,
        /** Happens where you aim. */ PLACE,
        /** Happens to you. */ SELF,
        /** Takes you somewhere else, so it comes last. */ MOVE
    }

    public interface Effect {
        /** Returns false if it fizzled (no target, say), so it doesn't use up the cooldown. */
        boolean cast(ServerPlayer p, Side side, Aim aim);
    }

    public Spell(ResourceLocation id, Pattern pattern, int cooldown, Effect effect) { this(id, pattern, cooldown, effect, Kind.PLACE); }
    public Spell(ResourceLocation id, Pattern pattern, int cooldown, Effect effect, Kind kind) { this(id, pattern, cooldown, effect, kind, null, List.of()); }

    public Component displayName() { return name != null ? name : Component.translatable("spell." + id.getNamespace() + "." + id.getPath()); }
    public Component description() { return Component.translatable("spell." + id.getNamespace() + "." + id.getPath() + ".desc"); }
    /** For the names of merged spells: "Blazing" of Fire Bolt, or "Bolt". */
    Component word(boolean last) { return Component.translatable("spell." + id.getNamespace() + "." + id.getPath() + (last ? ".last" : ".first")); }
}
