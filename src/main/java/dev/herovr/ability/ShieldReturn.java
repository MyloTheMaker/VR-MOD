package dev.herovr.ability;

import net.minecraft.server.level.ServerPlayer;

/** For the shield entity: "I'm back". */
public final class ShieldReturn {
    private ShieldReturn() {}
    public static void to(ServerPlayer p) { ShieldAbility.back(p); }
}
