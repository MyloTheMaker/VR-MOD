package dev.herovr.gear;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Gear that belongs together: something for the head, something for the back or belt, and something for a wrist. Wearing
 * all three gives the set's bonus (they're in ability/SetPowers, or next to the power they change). To add a set: a line
 * here, its gear in ModContent with .in(GearSet.X), and its name and bonus in the language file.
 */
public enum GearSet {
    VOLTAGE, EMBER, RIPTIDE, DUSK, BULWARK, STARDUST, LEAPER;

    private String key() { return "set.herovr." + name().toLowerCase(java.util.Locale.ROOT); }
    public Component label() { return Component.translatable(key()); }
    public Component bonus() { return Component.translatable(key() + ".bonus"); }

    private boolean has(Loadout l, GearSlot slot) { return l.item(slot) != null && l.item(slot).set() == this; }

    public boolean worn(Loadout l) {
        return has(l, GearSlot.HEAD) && (has(l, GearSlot.BACK) || has(l, GearSlot.BELT)) && (has(l, GearSlot.LEFT_WRIST) || has(l, GearSlot.RIGHT_WRIST));
    }

    public boolean worn(Player p) { return worn(Loadout.of(p)); }
}
