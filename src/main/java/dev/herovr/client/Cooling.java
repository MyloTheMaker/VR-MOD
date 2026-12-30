package dev.herovr.client;

import dev.herovr.ability.Ability;
import dev.herovr.gear.Side;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.HashMap;
import java.util.Map;

/** Your side's idea of what's still recharging, so a dash doesn't move you when the server would say no, and the HUD can show it. */
public final class Cooling {
    private Cooling() {}

    /** Shorter waits aren't worth showing or stopping. */
    private static final int WORTH = 15;

    private record Wait(int from, int until) {}

    private static final Map<Ability, Wait[]> ALL = new HashMap<>();

    /** Pressed: may it go? If so its wait starts. */
    static boolean press(LocalPlayer p, Side side, Ability a) {
        if (a.cooldown < WORTH) return true;
        Wait[] w = ALL.computeIfAbsent(a, k -> new Wait[2]);
        Wait now = w[side.ordinal()];
        if (now != null && p.tickCount < now.until && p.tickCount >= now.from) {
            p.playSound(SoundEvents.DISPENSER_FAIL, 0.25f, 1.6f);
            return false;
        }
        w[side.ordinal()] = new Wait(p.tickCount, p.tickCount + dev.herovr.gear.Upgrades.wait(p, a, side) + 1);
        return true;
    }

    /** 1 = just used, 0 = ready. */
    public static float left(LocalPlayer p, Side side, Ability a, float partial) {
        Wait[] w = ALL.get(a);
        Wait now = w == null ? null : w[side.ordinal()];
        if (now == null || p.tickCount < now.from || p.tickCount >= now.until) return 0;
        return (now.until - p.tickCount - partial) / (now.until - now.from);
    }

    static void clear() { ALL.clear(); }
}
