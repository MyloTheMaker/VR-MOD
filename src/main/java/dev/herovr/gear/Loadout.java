package dev.herovr.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.ability.PowerServer;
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
public record Loadout(List<ItemStack> gear, Optional<ResourceLocation> left, Optional<ResourceLocation> right, boolean powers, List<ResourceLocation> on) {
    public static final Loadout EMPTY = new Loadout(List.of(), Optional.empty(), Optional.empty(), true, List.of());

    public static final Codec<Loadout> CODEC = RecordCodecBuilder.create(i -> i.group(
        ItemStack.OPTIONAL_CODEC.listOf().fieldOf("gear").forGetter(Loadout::gear),
        ResourceLocation.CODEC.optionalFieldOf("left").forGetter(Loadout::left),
        ResourceLocation.CODEC.optionalFieldOf("right").forGetter(Loadout::right),
        Codec.BOOL.optionalFieldOf("powers", true).forGetter(Loadout::powers),
        ResourceLocation.CODEC.listOf().optionalFieldOf("on", List.of()).forGetter(Loadout::on)
    ).apply(i, Loadout::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Loadout> STREAM_CODEC = StreamCodec.composite(
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Loadout::gear,
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Loadout::left,
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Loadout::right,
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
        if (slot != GearSlot.SUIT && suited()) {
            ItemStack s = SuitItem.data(own(GearSlot.SUIT)).stack(slot);
            if (!s.isEmpty()) return s;
        }
        return own(slot);
    }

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

    /** The ability this hand fires, or null. */
    @Nullable
    public Ability selected(Side side) {
        Optional<ResourceLocation> id = side == Side.LEFT ? left : right;
        return id.map(Abilities::get).orElse(null);
    }

    /** Everything this side can use: its own wrist's gear first, then what the rest of the body gives. */
    public List<Ability> available(Side side) {
        List<Ability> out = new ArrayList<>();
        GearItem wrist = item(GearSlot.wrist(side));
        if (wrist != null) out.addAll(wrist.abilities);
        for (GearSlot s : GearSlot.values()) {
            GearItem g = s.side == null ? item(s) : null;
            if (g != null) for (Ability a : g.abilities) if (!out.contains(a)) out.add(a);
        }
        return out;
    }

    public boolean provides(Ability a, Side side) { return available(side).contains(a); }

    public Loadout withGear(GearSlot slot, ItemStack stack) {
        List<ItemStack> g = new ArrayList<>();
        for (GearSlot s : GearSlot.values()) g.add(s == slot ? stack.copy() : own(s));
        Loadout next = new Loadout(List.copyOf(g), left, right, powers, on);
        // putting a suit on suits you up
        if (slot == GearSlot.SUIT && stack.getItem() instanceof SuitItem && !ItemStack.matches(own(slot), stack)) next = next.withOn(Abilities.SUIT_UP, true);
        // a new gadget on a wrist is what you want to use
        if (slot.side != null && stack.getItem() instanceof GearItem item && !own(slot).is(item))
            for (Ability a : item.abilities) if (a.handed) return next.withSelected(slot.side, a);
        return next;
    }

    public Loadout withSelected(Side side, Ability a) {
        return side == Side.LEFT ? new Loadout(gear, Optional.of(a.id), right, powers, on)
            : new Loadout(gear, left, Optional.of(a.id), powers, on);
    }

    public Loadout withPowers(boolean v) { return new Loadout(gear, left, right, v, on); }

    public Loadout withOn(Ability a, boolean v) {
        Set<ResourceLocation> s = new LinkedHashSet<>(on);
        if (v) s.add(a.id); else s.remove(a.id);
        return new Loadout(gear, left, right, powers, List.copyOf(s));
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
        if (fixed != l) set(p, fixed);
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
        return new Loadout(gear, pick(Side.LEFT), pick(Side.RIGHT), powers, keep);
    }

    private Optional<ResourceLocation> pick(Side side) {
        Ability now = selected(side);
        if (now != null && now.handed && provides(now, side)) return Optional.of(now.id);
        // by itself a hand only takes its wrist's powers or spells; the rest you pick on the wheel, so a hood alone doesn't take over your clicks
        for (GearSlot s : new GearSlot[]{GearSlot.wrist(side), GearSlot.TOME}) {
            GearItem g = item(s);
            if (g != null) for (Ability a : g.abilities) if (a.handed) return Optional.of(a.id);
        }
        return Optional.empty();
    }
}
