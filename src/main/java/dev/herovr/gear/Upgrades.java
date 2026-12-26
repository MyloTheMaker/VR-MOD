package dev.herovr.gear;

import dev.herovr.ability.Ability;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/**
 * Mk II gear. The same item with another model, made at the Hero's Bench. Whatever power comes from it reaches further, hits
 * harder and is ready sooner by itself; what else each one does is where its power is, and asks {@link #wears} or {@link #is}.
 * To add one: a line in ITEMS, a "(name)_mk2" model and an upgrade() recipe in tools/gen_assets.py, and "upgrade.herovr.(name)" in the language file.
 */
public final class Upgrades {
    private Upgrades() {}

    public static final List<Supplier<? extends Item>> ITEMS = List.of(
        ModContent.WEB_SHOOTER, ModContent.REPULSOR, ModContent.SHIELD, ModContent.BRACERS, ModContent.GRAVITY_GLOVE, ModContent.FROST_GAUNTLET,
        ModContent.PHOTON_BRACER, ModContent.GRAPPLE_LAUNCHER, ModContent.ENERGY_WHIP, ModContent.SONIC_CANNON, ModContent.DRILL_GAUNTLET,
        ModContent.MASK, ModContent.LASER_VISOR, ModContent.CLOAK, ModContent.JET_PACK, ModContent.HOVERBOARD, ModContent.MISSILE_RACK);

    private static final float POWER = 1.3f, WAIT = 0.75f;
    private static final double RANGE = 1.5;

    public static boolean can(Item item) {
        for (var s : ITEMS) if (s.get() == item) return true;
        return false;
    }

    public static boolean is(ItemStack s) { return s.getOrDefault(ModContent.MK.get(), 1) > 1; }

    public static ItemStack upgraded(ItemStack s) {
        ItemStack out = s.copy();
        out.set(ModContent.MK.get(), 2);
        return out;
    }

    /** Wearing an upgraded one of these? */
    public static boolean wears(Player p, Item item) {
        Loadout l = Loadout.of(p);
        for (GearSlot s : GearSlot.values()) if (l.gear(s).is(item) && is(l.gear(s))) return true;
        return false;
    }

    /** Is the one on this wrist upgraded? */
    public static boolean on(Player p, Side side) { return is(Loadout.of(p).gear(GearSlot.wrist(side))); }

    /** Does this power come from something upgraded? The hand's own gear goes first, as in Loadout.available. */
    public static boolean on(Player p, Ability a, Side side) {
        Loadout l = Loadout.of(p);
        if (gives(l, GearSlot.wrist(side), a)) return is(l.gear(GearSlot.wrist(side)));
        for (GearSlot s : GearSlot.values()) if (s.side == null && gives(l, s, a)) return is(l.gear(s));
        return false;
    }

    private static boolean gives(Loadout l, GearSlot s, Ability a) {
        GearItem g = l.item(s);
        return g != null && g.abilities(l.gear(s)).contains(a);
    }

    public static int wait(Player p, Ability a, Side side) { return Math.round(a.wait(p) * (on(p, a, side) ? WAIT : 1)); }

    /** For what's drawn on your own screen. */
    public static double range(Player p, Ability a, Side side) { return on(p, a, side) ? RANGE : 1; }

    // ---- while a power is at work on the server (also what it does later: ability/Later, entity/PowerShot)

    private static boolean now;

    /** Is the power that's at work right now from something upgraded? */
    public static boolean now() { return now; }
    public static float power() { return now ? POWER : 1; }
    public static double range() { return now ? RANGE : 1; }

    public static void run(boolean upgraded, Runnable work) {
        boolean was = now;
        now = upgraded;
        try { work.run(); } finally { now = was; }
    }
}
