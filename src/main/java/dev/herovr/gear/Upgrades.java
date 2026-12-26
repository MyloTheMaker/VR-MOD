package dev.herovr.gear;

import dev.herovr.ability.Ability;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What upgrades do. Every gadget has a tree of them (gear/Tree), and remembers which steps it has. Whatever a power of an
 * upgraded gadget does takes them into account by itself: the damage in Shock.hurt, the distance in Ray.cast, and so on.
 * ITEMS also look different as a Mk II (a "(name)_mk2" model from tools/gen_assets.py) and can do something new, which is
 * where that power is, and asks {@link #wears} or {@link #now}. "upgrade.herovr.(name)" in the language file says what.
 */
public final class Upgrades {
    private Upgrades() {}

    public static final List<Supplier<? extends Item>> ITEMS = List.of(
        ModContent.WEB_SHOOTER, ModContent.REPULSOR, ModContent.SHIELD, ModContent.BRACERS, ModContent.GRAVITY_GLOVE, ModContent.FROST_GAUNTLET,
        ModContent.PHOTON_BRACER, ModContent.GRAPPLE_LAUNCHER, ModContent.ENERGY_WHIP, ModContent.SONIC_CANNON, ModContent.DRILL_GAUNTLET,
        ModContent.MASK, ModContent.LASER_VISOR, ModContent.CLOAK, ModContent.JET_PACK, ModContent.HOVERBOARD, ModContent.MISSILE_RACK);

    public static boolean can(Item item) {
        for (var s : ITEMS) if (s.get() == item) return true;
        return false;
    }

    public static List<String> has(ItemStack s) { return s.getOrDefault(ModContent.UPGRADES.get(), List.of()); }
    /** 1, or 2 or 3 once it's a Mk II or Mk III. */
    public static int mk(ItemStack s) { List<String> h = has(s); return h.isEmpty() ? 1 : h.contains("mk3") ? 3 : h.contains("mk2") ? 2 : 1; }
    public static boolean is(ItemStack s) { return mk(s) > 1; }

    public static ItemStack with(ItemStack s, String... more) {
        List<String> h = new java.util.ArrayList<>(has(s));
        for (String m : more) if (!h.contains(m)) h.add(m);
        ItemStack out = s.copy();
        if (h.isEmpty()) out.remove(ModContent.UPGRADES.get()); else out.set(ModContent.UPGRADES.get(), List.copyOf(h));
        return out;
    }

    /** How much better one power of one gadget is (parts, by Tree.Stat), and the perks that come along. */
    public record Boost(int mk, float[] more, Map<Perk, Integer> perks) {
        public static final Boost NONE = new Boost(1, new float[Tree.Stat.values().length], Map.of());
        public float of(Tree.Stat s) { return 1 + more[s.ordinal()]; }
    }

    private record Key(Item item, List<String> has) {}
    private static final Map<Key, Map<Perk, Integer>> PERKS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<Key, Map<Ability, Boost>> BOOSTS = new java.util.concurrent.ConcurrentHashMap<>();

    public static Map<Perk, Integer> perks(ItemStack s) {
        List<String> has = has(s);
        if (has.isEmpty()) return Map.of();
        return PERKS.computeIfAbsent(new Key(s.getItem(), has), k -> {
            Map<Perk, Integer> out = new java.util.EnumMap<>(Perk.class);
            Tree t = Tree.of(k.item);
            if (t != null) for (Tree.Node n : t.nodes) if (n.perk() != null && has.contains(n.id())) out.merge(n.perk(), n.level(), Math::max);
            return out;
        });
    }

    public static Boost boost(ItemStack s, Ability a) {
        List<String> has = has(s);
        if (has.isEmpty()) return Boost.NONE;
        return BOOSTS.computeIfAbsent(new Key(s.getItem(), has), k -> new java.util.concurrent.ConcurrentHashMap<>()).computeIfAbsent(a, k -> {
            int mk = mk(s);
            float[] more = new float[Tree.Stat.values().length];
            if (mk > 1) {
                java.util.Arrays.fill(more, mk > 2 ? 0.25f : 0.1f);
                if (can(s.getItem())) { more[Tree.Stat.REACH.ordinal()] += 0.3f; more[Tree.Stat.POWER.ordinal()] += 0.1f; }
            }
            Tree t = Tree.of(s.getItem());
            if (t != null) for (Tree.Node n : t.nodes) if (n.power() == a && has.contains(n.id())) more[n.stat().ordinal()] += n.much();
            return new Boost(mk, more, perks(s));
        });
    }

    /** Wearing an upgraded one of these? */
    public static boolean wears(Player p, Item item) {
        Loadout l = Loadout.of(p);
        for (GearSlot s : GearSlot.values()) if (l.gear(s).is(item) && is(l.gear(s))) return true;
        return false;
    }

    /** Is the one on this wrist upgraded? */
    public static boolean on(Player p, Side side) { return is(Loadout.of(p).gear(GearSlot.wrist(side))); }

    /** From whatever gives this power. The hand's own gear goes first, as in Loadout.available. */
    public static Boost boost(Player p, Ability a, Side side) {
        Loadout l = Loadout.of(p);
        if (gives(l, GearSlot.wrist(side), a)) return boost(l.gear(GearSlot.wrist(side)), a);
        for (GearSlot s : GearSlot.values()) if (s.side == null && gives(l, s, a)) return boost(l.gear(s), a);
        return Boost.NONE;
    }

    private static boolean gives(Loadout l, GearSlot s, Ability a) {
        GearItem g = l.item(s);
        return g != null && g.abilities(l.gear(s)).contains(a);
    }

    public static int wait(Player p, Ability a, Side side) { return Math.round(a.wait(p) / boost(p, a, side).of(Tree.Stat.QUICK)); }

    /** For what's drawn on your own screen. */
    public static double range(Player p, Ability a, Side side) { return boost(p, a, side).of(Tree.Stat.REACH); }
    /** For how it moves you. */
    public static double speed(Player p, Ability a, Side side) { return boost(p, a, side).of(Tree.Stat.SPEED); }
    public static double speed(Player p, Ability a) { return speed(p, a, Side.RIGHT); }

    // ---- while a power is at work on the server (also what it does later: ability/Later and the things it throws)

    private static Boost now = Boost.NONE;

    public static Boost boost() { return now; }
    /** Is the power that's at work right now from something upgraded? */
    public static boolean now() { return now.mk > 1; }
    public static float power() { return now.of(Tree.Stat.POWER); }
    public static double range() { return now.of(Tree.Stat.REACH); }
    public static double wide() { return now.of(Tree.Stat.AREA); }
    public static int last(int ticks) { return Math.round(ticks * now.of(Tree.Stat.LASTS)); }

    public static void run(Boost b, Runnable work) {
        Boost was = now;
        now = b;
        try { work.run(); } finally { now = was; }
    }
}
