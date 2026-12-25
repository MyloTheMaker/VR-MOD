package dev.herovr.magic;

import com.mojang.serialization.Codec;
import dev.herovr.HeroVR;
import dev.herovr.gear.Awards;
import dev.herovr.gear.ModContent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Everything a player has drawn into their tome. Never changes; a new one replaces it. */
public final class Sigils {
    public static final int MAX = 16;
    public static final Sigils EMPTY = new Sigils(List.of());
    public static final Codec<Sigils> CODEC = Sigil.CODEC.listOf().xmap(Sigils::new, s -> s.list);
    public static final StreamCodec<RegistryFriendlyByteBuf, Sigils> STREAM_CODEC = Sigil.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Sigils::new, s -> s.list);

    public final List<Sigil> list;
    private List<Spell> spells;

    public Sigils(List<Sigil> list) { this.list = List.copyOf(list); }

    public static Sigils of(Player p) { return p.getData(ModContent.SIGILS); }

    /** As something to cast, in the same order. Null where nothing of it is left. */
    public synchronized List<Spell> spells() {
        if (spells != null) return spells;
        List<Spell> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Sigil s = list.get(i);
            List<Spell> parts = s.parts();
            out.add(parts.isEmpty() || s.shape().length != Pattern.PACKED ? null : new Spell(HeroVR.id("sigil/" + i), Pattern.own(Pattern.unpack(s.shape())), Sigil.cooldown(parts),
                (p, side, aim) -> Spells.merged(p, side, aim, parts), Spell.Kind.PLACE, Sigil.name(s.name(), parts), parts));
        }
        return spells = out;
    }

    /** The spell whose pattern this one could be mistaken for, or null. except = the sigil that's being redrawn. */
    @Nullable
    public Spell clash(double[][] shape, int except) {
        Pattern mine = Pattern.own(shape);
        for (Spell s : Spells.all()) if (close(mine, s.pattern())) return s;
        List<Spell> own = spells();
        for (int i = 0; i < own.size(); i++) if (i != except && own.get(i) != null && close(mine, own.get(i).pattern())) return own.get(i);
        return null;
    }

    /** The best match wins, so two may be a bit alike: a heart and a circle are fine, a square and a circle aren't. */
    private static boolean close(Pattern a, Pattern b) { return Math.min(a.badness(b.shape), b.badness(a.shape)) < 0.75; }

    /** From the network: index -1 = a new one, an empty shape = throw it away. */
    public static boolean edit(ServerPlayer p, int index, Sigil s) {
        List<Sigil> l = new ArrayList<>(of(p).list);
        if (index < -1 || index >= l.size()) return false;
        if (s.shape().length == 0) {
            if (index < 0) return false;
            l.remove(index);
        } else {
            List<net.minecraft.resources.ResourceLocation> spells = s.spells().stream().distinct().filter(id -> Spells.get(id) != null).toList();
            if (spells.isEmpty() || spells.size() > Sigil.MAX_SPELLS || s.shape().length != Pattern.PACKED || Pattern.length(Pattern.unpack(s.shape())) < 0.9) return false;
            if (index < 0 && l.size() >= MAX || of(p).clash(Pattern.unpack(s.shape()), index) != null) return false;
            Sigil clean = new Sigil(net.minecraft.util.StringUtil.filterText(s.name()).strip(), spells, s.shape());
            if (index < 0) l.add(clean); else l.set(index, clean);
            Awards.give(p, "sigil");
        }
        p.setData(ModContent.SIGILS, new Sigils(l));
        return true;
    }

    @Override public boolean equals(Object o) { return o instanceof Sigils s && Objects.equals(s.list, list); }
    @Override public int hashCode() { return list.hashCode(); }
}
