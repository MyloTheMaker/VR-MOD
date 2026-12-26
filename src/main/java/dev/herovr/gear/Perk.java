package dev.herovr.gear;

import dev.herovr.ability.PerkEffects;

import java.util.Locale;

/** What a signature or fit step gives: something that happens to whoever the gadget's powers hit, or something for you while you wear it. {@link PerkEffects} does it. */
public enum Perk {
    // when it hits
    BURN, FREEZE, CHAIN, POISON, LEECH, STUN, BLAST, MARK, PULL, WEAKEN, KNOCK,
    // while you wear it
    JUMP, REGEN, HASTE, FEATHER, GILLS, FIREPROOF,
    PLATING, HEART, BULWARK, SWIFT;

    public String key() { return name().toLowerCase(Locale.ROOT); }
    public boolean onHit() { return ordinal() <= KNOCK.ordinal(); }
    /** Is there more of it in a second step? */
    public boolean steps() { return ordinal() <= HASTE.ordinal(); }
}
