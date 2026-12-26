package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Gravity glove: point and hold to grab a creature or item, move your hand to move it (reach out to push it away), flick and let go to throw. */
final class TelekinesisAbility extends Ability {
    private static final class Grab {
        final Entity e;
        final double dist, reach;
        Vec3 last, speed = Vec3.ZERO;
        Grab(Entity e, double dist, double reach, Vec3 last) { this.e = e; this.dist = dist; this.reach = reach; this.last = last; }
    }

    private static final Map<UUID, Grab[]> GRABS = new HashMap<>();

    TelekinesisAbility() { super(HeroVR.id("telekinesis"), Kind.HOLD, 6); }

    @Override public boolean tracked() { return true; }

    private static Grab[] grabs(ServerPlayer p) { return GRABS.computeIfAbsent(p.getUUID(), k -> new Grab[2]); }
    static void drop(ServerPlayer p, Side side) { grabs(p)[side.ordinal()] = null; }
    static void forget(ServerPlayer p) { GRABS.remove(p.getUUID()); }

    /** How far out your hand is along where it points, so reaching out pushes. */
    private static double reach(ServerPlayer p, Aim a) { return a.pos().subtract(p.getEyePosition()).dot(a.dir()) / p.getScale(); }

    @Override
    public void start(ServerPlayer p, Side side, Aim aim) {
        Ray hit = Ray.cast(p, aim, 28, 0.7);
        Entity e = hit.entity();
        if (e == null || e.getType().is(Tags.EntityTypes.BOSSES)) {
            drop(p, side);
            return;
        }
        e.stopRiding();
        double d = Mth.clamp(e.getBoundingBox().getCenter().distanceTo(aim.pos()), 2.5, 14);
        grabs(p)[side.ordinal()] = new Grab(e, d, reach(p, aim), e.getBoundingBox().getCenter());
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
        Net.buzz(p, side.ordinal(), 0.1f, 0.8f);
    }

    @Override
    public void hold(ServerPlayer p, Side side, int ticks) {
        Grab g = grabs(p)[side.ordinal()];
        if (g == null) return;
        Aim aim = PowerServer.aim(p, side);
        Vec3 now = g.e.getBoundingBox().getCenter();
        if (!g.e.isAlive() || g.e.level() != p.level() || now.distanceTo(aim.pos()) > 60) { drop(p, side); return; }
        double d = Mth.clamp(g.dist + (reach(p, aim) - g.reach) * 12, 2, 20);
        Vec3 want = aim.pos().add(aim.dir().scale(d));
        g.speed = g.speed.scale(0.5).add(want.subtract(g.last).scale(0.5));
        g.last = want;
        Vec3 v = want.subtract(now).scale(0.35);
        if (v.length() > 1.8) v = v.normalize().scale(1.8);
        g.e.setDeltaMovement(v);
        g.e.hurtMarked = true;
        g.e.fallDistance = 0;
        int color = GearItem.glow(Loadout.of(p), GearSlot.wrist(side), 0xA06EFF);
        if (ticks % 2 == 0) Net.beam(p, aim.pos(), now, 0x90000000 | color, 0.03f, 4);
        if (ticks % 6 == 0) Net.buzz(p, side.ordinal(), 0.05f, 0.2f);
    }

    @Override
    public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
        Grab g = grabs(p)[side.ordinal()];
        drop(p, side);
        if (g == null || !g.e.isAlive()) return;
        Vec3 v = g.speed.scale(1.7 * dev.herovr.gear.Upgrades.range());
        double most = 3.2 * dev.herovr.gear.Upgrades.range();
        if (v.length() > most) v = v.normalize().scale(most);
        if (v.length() < 0.25) return;
        dev.herovr.gear.Awards.give(p, "throw");
        g.e.setDeltaMovement(v.add(0, 0.1, 0));
        g.e.hurtMarked = true;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.4f, 1.5f);
        Net.buzz(p, side.ordinal(), 0.12f, 1f);
    }
}
