package dev.herovr.gear;

import dev.herovr.HeroVR;
import net.minecraft.server.level.ServerPlayer;

/** Gives the mod's own advancements (data/herovr/advancement). Their criteria are "impossible", so only this can. */
public final class Awards {
    private Awards() {}

    /** Returns true the first time. */
    public static boolean give(ServerPlayer p, String advancement, String criterion) {
        if (p.server == null || p instanceof net.neoforged.neoforge.common.util.FakePlayer) return false;
        var a = p.server.getAdvancements().get(HeroVR.id(advancement));
        return a != null && p.getAdvancements().award(a, criterion);
    }

    public static boolean give(ServerPlayer p, String advancement) { return give(p, advancement, "done"); }
}
