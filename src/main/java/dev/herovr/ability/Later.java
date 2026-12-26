package dev.herovr.ability;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Things a power keeps doing after the button: waves, falling stars, smoke. They stop when the player leaves the world. */
public final class Later {
    private Later() {}

    private static final class Job {
        final ServerPlayer p; final ServerLevel level; final int every; final IntPredicate step;
        int wait, n;
        final dev.herovr.gear.Upgrades.Boost upgraded = dev.herovr.gear.Upgrades.boost();
        Job(ServerPlayer p, int every, IntPredicate step) { this.p = p; this.level = p.serverLevel(); this.every = every; this.step = step; }
    }

    private static final List<Job> JOBS = new ArrayList<>();

    /** Calls step(0), step(1)... with this many ticks in between, starting next tick, until it says false. */
    static void repeat(ServerPlayer p, int every, IntPredicate step) { JOBS.add(new Job(p, every, step)); }

    public static void tick() {
        if (JOBS.isEmpty()) return;
        List<Job> done = new ArrayList<>();
        for (Job j : List.copyOf(JOBS)) {
            if (j.p.isRemoved() || j.p.level() != j.level) { done.add(j); continue; }
            if (j.wait-- > 0) continue;
            j.wait = j.every - 1;
            dev.herovr.gear.Upgrades.run(j.upgraded, () -> { if (!j.step.test(j.n++)) done.add(j); });
        }
        JOBS.removeAll(done);
    }

    public static void clear() { JOBS.clear(); }
}
