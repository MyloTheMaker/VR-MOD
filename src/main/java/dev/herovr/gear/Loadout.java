package dev.herovr.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.ability.PowerServer;
import dev.herovr.suit.MechItem;
import dev.herovr.suit.SuitItem;
import dev.herovr.suit.Suits;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a player is wearing, which ability each hand has picked, and which toggles are on. Saved with the player, kept
 * on death, and synced to everyone who can see them. Treat it as unchangeable: make a new one with the with... methods
 * and hand it to {@link #set}.
 */
public record Loadout(List<ItemStack> gear, Picks picks, boolean powers, List<ResourceLocation> on) {
    /** What each hand's two buttons do. The second one is the grip in VR, and the mouse or key with Alt on a flat screen. */
    public record Picks(Optional<ResourceLocation> left, Optional<ResourceLocation> right, Optional<ResourceLocation> left2, Optional<ResourceLocation> right2) {
        static final Picks NONE = new Picks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        static final com.mojang.serialization.MapCodec<Picks> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.optionalFieldOf("left").forGetter(Picks::left), ResourceLocation.CODEC.optionalFieldOf("right").forGetter(Picks::right),
            ResourceLocation.CODEC.optionalFieldOf("left2").forGetter(Picks::left2), ResourceLocation.CODEC.optionalFieldOf("right2").forGetter(Picks::right2)).apply(i, Picks::new));
        private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<ResourceLocation>> ONE = ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);
        static final StreamCodec<io.netty.buffer.ByteBuf, Picks> STREAM_CODEC = StreamCodec.composite(ONE, Picks::left, ONE, Picks::right, ONE, Picks::left2, ONE, Picks::right2, Picks::new);

        Optional<ResourceLocation> get(Side side, boolean second) { return side == Side.LEFT ? second ? left2 : left : second ? right2 : right; }

        Picks with(Side side, boolean second, Optional<ResourceLocation> a) {
            boolean l = side == Side.LEFT;
            return new Picks(l && !second ? a : left, !l && !second ? a : right, l && second ? a : left2, !l && second ? a : right2);
        }
    }

    public static final Loadout EMPTY = new Loadout(List.of(), Picks.NONE, true, List.of());

    public static final Codec<Loadout> CODEC = RecordCodecBuilder.create(i -> i.group(
        ItemStack.OPTIONAL_CODEC.listOf().fieldOf("gear").forGetter(Loadout::gear),
        Picks.CODEC.forGetter(Loadout::picks),
        Codec.BOOL.optionalFieldOf("powers", true).forGetter(Loadout::powers),
        ResourceLocation.CODEC.listOf().optionalFieldOf("on", List.of()).forGetter(Loadout::on)
    ).apply(i, Loadout::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Loadout> STREAM_CODEC = StreamCodec.composite(
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Loadout::gear,
        Picks.STREAM_CODEC, Loadout::picks,
        ByteBufCodecs.BOOL, Loadout::powers,
        ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Loadout::on,
        Loadout::new);

    public static Loadout of(Player p) { return p.getData(ModContent.LOADOUT); }

    /** Server only: tidy up, save, sync, and tell abilities that got switched off by the change. */
    public static void set(ServerPlayer p, Loadout next) {
        Loadout before = of(p);
        String was = Suits.heroName(p);
        Loadout after = next.tidy();
        p.setData(ModContent.LOADOUT, after);
        if (!was.equals(Suits.heroName(p))) p.refreshDisplayName(); // before anything announces you by name
        for (ResourceLocation id : before.on) if (!after.on.contains(id)) toggled(p, id, false);
        for (ResourceLocation id : after.on) if (!before.on.contains(id)) toggled(p, id, true);
        PowerServer.gearChanged(p, after);
        dev.herovr.ability.SetPowers.changed(p, before, after);
        if (!after.isBare() && Awards.give(p, "suit_up"))
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable(dev.herovr.vr.VR.isVR(p) ? "tip.herovr.vr" : "tip.herovr.flat"));
    }

    private static void toggled(ServerPlayer p, ResourceLocation id, boolean on) {
        Ability a = Abilities.get(id);
        if (a != null) a.toggled(p, on);
    }

    /** What counts as worn there: the suit's gear while you're suited up, otherwise (or where the suit has nothing) your own. */
    public ItemStack gear(GearSlot slot) {
        if (own(slot).getItem() instanceof dev.herovr.norse.HammerItem) return own(slot); // whatever you have on
        if (slot != GearSlot.SUIT && suited()) {
            ItemStack s = SuitItem.data(own(GearSlot.SUIT)).stack(slot);
            if (!s.isEmpty()) return s;
            if (own(slot).isEmpty() && own(GearSlot.SUIT).getItem() instanceof MechItem) return MechItem.hardware(own(GearSlot.SUIT), slot);
        }
        return own(slot);
    }

    /** Is what counts as worn there part of a mechanical suit itself? Then the suit is what you see. */
    public boolean builtIn(GearSlot slot) {
        return slot != GearSlot.SUIT && suited() && own(GearSlot.SUIT).getItem() instanceof MechItem && own(slot).isEmpty()
            && SuitItem.data(own(GearSlot.SUIT)).stack(slot).isEmpty() && !MechItem.hardware(own(GearSlot.SUIT), slot).isEmpty();
    }

    /** In a mechanical suit? */
    public boolean armored() { return suited() && own(GearSlot.SUIT).getItem() instanceof MechItem; }

    /** Wearing a super suit, and suited up. */
    public boolean suited() { return own(GearSlot.SUIT).getItem() instanceof SuitItem && on.contains(Abilities.SUIT_UP.id); }

    /** Should this gear be drawn? A suit can hide it, and a shade is only a shape. */
    public boolean showsGear() { return !on.contains(Abilities.SHADE_FORM.id) && (!suited() || SuitItem.data(own(GearSlot.SUIT)).showGear()); }

    /** What is really in the slot. */
    public ItemStack own(GearSlot slot) {
        return slot.ordinal() < gear.size() ? gear.get(slot.ordinal()) : ItemStack.EMPTY;
    }

    @Nullable
    public GearItem item(GearSlot slot) {
        return gear(slot).getItem() instanceof GearItem g ? g : null;
    }

    public boolean isBare() {
        for (GearSlot s : GearSlot.values()) if (item(s) != null) return false;
        return true;
    }

    public boolean wears(net.minecraft.world.item.Item item) {
        for (GearSlot s : GearSlot.values()) if (gear(s).is(item)) return true;
        return false;
    }

    public boolean isOn(Ability a) { return on.contains(a.id); }

    /** The ability this hand's first button fires, or null. */
    @Nullable
    public Ability selected(Side side) { return selected(side, false); }

    /** Or the second one's. That can also be a toggle. */
    @Nullable
    public Ability selected(Side side, boolean second) { return picks.get(side, second).map(Abilities::get).orElse(null); }

    /** Everything this side can use: its own wrist's gear first, then what the rest of the body gives. */
    public List<Ability> available(Side side) {
        List<Ability> out = new ArrayList<>();
        GearItem wrist = item(GearSlot.wrist(side));
        if (wrist != null) out.addAll(wrist.abilities(gear(GearSlot.wrist(side))));
        for (GearSlot s : GearSlot.values()) {
            GearItem g = s.side == null ? item(s) : null;
            if (g instanceof MechItem && !suited()) out.add(Abilities.SUIT_UP); // the rest is in the suit, not on you
            else if (g != null) for (Ability a : g.abilities(gear(s))) if (!out.contains(a)) out.add(a);
        }
        return out;
    }

    public boolean provides(Ability a, Side side) { return available(side).contains(a); }

    public Loadout withGear(GearSlot slot, ItemStack stack) {
        List<ItemStack> g = new ArrayList<>();
        for (GearSlot s : GearSlot.values()) g.add(s == slot ? stack.copy() : own(s));
        Loadout next = new Loadout(List.copyOf(g), picks, powers, on);
        // putting a suit on suits you up, but a mechanical one waits to be called
        if (slot == GearSlot.SUIT && stack.getItem() instanceof MechItem && !own(slot).is(stack.getItem())) next = next.withOn(Abilities.SUIT_UP, false);
        else if (slot == GearSlot.SUIT && !(stack.getItem() instanceof MechItem) && stack.getItem() instanceof SuitItem && !ItemStack.matches(own(slot), stack)) next = next.withOn(Abilities.SUIT_UP, true);
        // a new gadget on a wrist is what you want to use
        if (slot.side != null && stack.getItem() instanceof GearItem item && !own(slot).is(item))
            for (Ability a : item.abilities(stack)) if (a.handed) return next.withPicks(picks.with(slot.side, false, Optional.of(a.id)).with(slot.side, true, Optional.empty())); // tidy finds the second
        return next;
    }

    private Loadout withPicks(Picks p) { return new Loadout(gear, p, powers, on); }

    public Loadout withSelected(Side side, Ability a) { return withSelected(side, a, false); }

    /** Puts it on one of a hand's two buttons. If it was on the other one, they swap. */
    public Loadout withSelected(Side side, Ability a, boolean second) {
        Picks p = picks;
        if (selected(side, !second) == a) p = p.with(side, !second, picks.get(side, second));
        return withPicks(p.with(side, second, Optional.of(a.id)));
    }

    public Loadout withPowers(boolean v) { return new Loadout(gear, picks, v, on); }

    public Loadout withOn(Ability a, boolean v) {
        Set<ResourceLocation> s = new LinkedHashSet<>(on);
        if (v) s.add(a.id); else s.remove(a.id);
        return new Loadout(gear, picks, powers, List.copyOf(s));
    }

    /** Hands back anything sitting in a slot it no longer belongs in (the shield used to go on your back). */
    public static void fixSlots(ServerPlayer p) {
        Loadout l = of(p), fixed = l;
        for (GearSlot s : GearSlot.values()) {
            if (!(l.own(s).getItem() instanceof GearItem g) || g.type == s.type) continue;
            fixed = fixed.withGear(s, ItemStack.EMPTY);
            ItemStack back = l.own(s).copy();
            if (!p.getInventory().add(back)) p.drop(back, false);
        }
        if (fixed != l || !fixed.tidy().picks.equals(fixed.picks)) set(p, fixed); // or saved before hands had two buttons
    }

    /** Which arm the shield is on, or null. */
    @Nullable
    public Side shieldSide() {
        for (Side s : Side.values()) if (gear(GearSlot.wrist(s)).is(ModContent.SHIELD.get())) return s;
        return null;
    }

    /** Drops picks and toggles the gear no longer gives, and gives a hand its wrist's first ability by default. */
    private Loadout tidy() {
        List<ResourceLocation> keep = on.stream().filter(id -> {
            Ability a = Abilities.get(id);
            return a != null && (provides(a, Side.LEFT) || provides(a, Side.RIGHT));
        }).toList();
        Picks p = Picks.NONE;
        for (Side s : Side.values()) {
            Optional<ResourceLocation> first = pick(s);
            p = p.with(s, false, first).with(s, true, second(s, first.map(Abilities::get).orElse(null)));
        }
        return new Loadout(gear, p, powers, keep);
    }

    /** By itself, the second button gets another power of the gadget the first one comes from. */
    private Optional<ResourceLocation> second(Side side, @Nullable Ability first) {
        Ability now = selected(side, true);
        if (now != null && now != first && provides(now, side)) return Optional.of(now.id);
        if (first == null) return Optional.empty();
        for (GearSlot s : GearSlot.values()) {
            GearItem g = s.side == null || s.side == side ? item(s) : null;
            if (g != null && g.abilities(gear(s)).contains(first)) for (Ability a : g.abilities(gear(s))) if (a != first) return Optional.of(a.id);
        }
        return Optional.empty();
    }

    private Optional<ResourceLocation> pick(Side side) {
        Ability now = selected(side);
        if (now != null && now.handed && provides(now, side)) return Optional.of(now.id);
        // by itself a hand only takes its wrist's powers or spells; the rest you pick on the wheel, so a hood alone doesn't take over your clicks
        for (GearSlot s : new GearSlot[]{GearSlot.wrist(side), GearSlot.TOME}) {
            GearItem g = item(s);
            if (g != null) for (Ability a : g.abilities(gear(s))) if (a.handed) return Optional.of(a.id);
        }
        return Optional.empty();
    }
}
