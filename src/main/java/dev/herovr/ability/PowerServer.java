package dev.herovr.ability;

import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.gear.Upgrades;
import dev.herovr.mixin.ServerConnectionAccessor;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Runs abilities on the server: checks you wear the gear, keeps cooldowns, and tracks what each hand is holding down. */
public final class PowerServer {
    private PowerServer() {}

    private static final class State {
        final Ability[] held = new Ability[2];
        final long[] since = new long[2];
        final boolean[] line = new boolean[2];
        /** Highest point since the ground, and whether a power has been breaking the fall. */
        double top = -1e9;
        boolean powered;
        final Map<ResourceLocation, Long> ready = new HashMap<>();
        final Aim[] aim = new Aim[2];
        final long[] aimAt = new long[2];
        long safeUntil;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }

    /** From the network. Everything in here is a request, not a fact. */
    public static void use(ServerPlayer p, ResourceLocation id, Side side, boolean press, Vec3 pos, Vec3 dir) {
        Ability a = Abilities.get(id);
        if (a == null) return;
        State s = state(p);
        int i = side.ordinal();
        long now = p.level().getGameTime();
        Aim aim = checked(p, pos, dir);
        if (!press) {
            if (s.held[i] == a) {
                s.held[i] = null;
                Net.holding(p, side, null);
                int held = (int) Math.max(0, now - s.since[i]);
                Upgrades.run(Upgrades.boost(p, a, side), () -> a.release(p, side, aim, held));
            }
            return;
        }
        Loadout l = Loadout.of(p);
        if (!p.isAlive() || p.isSpectator() || !l.provides(a, side)) return;
        if (a.kind == Ability.Kind.TOGGLE) {
            toggle(p, a);
            return;
        }
        if (now < s.ready.getOrDefault(cooldownKey(a, side), 0L)) return;
        s.ready.put(cooldownKey(a, side), now + Upgrades.wait(p, a, side));
        if (a.kind == Ability.Kind.HOLD) {
            s.held[i] = a;
            Net.holding(p, side, a);
            s.since[i] = now;
        } else Net.acted(p, side, a, false);
        Upgrades.run(Upgrades.boost(p, a, side), () -> a.start(p, side, aim));
    }

    /** Where a held power's hand is now, from the player themselves (so it works without Vivecraft on the server). */
    public static void track(ServerPlayer p, Side side, Vec3 pos, Vec3 dir) {
        State s = state(p);
        if (s.held[side.ordinal()] == null) return;
        s.aim[side.ordinal()] = checked(p, pos, dir);
        s.aimAt[side.ordinal()] = p.level().getGameTime();
    }

    public static Aim aim(ServerPlayer p, Side side) {
        State s = state(p);
        Aim a = s.aim[side.ordinal()];
        return a != null && p.level().getGameTime() - s.aimAt[side.ordinal()] < 5 ? a : dev.herovr.vr.VR.aim(p, side);
    }

    public static boolean holding(ServerPlayer p, Side side, Ability a) { return state(p).held[side.ordinal()] == a; }

    /** For things that aren't abilities on a button (gestures, spells): true, and starts the wait, if it's ready. */
    public static boolean ready(ServerPlayer p, ResourceLocation what, int cooldown) {
        State s = state(p);
        long now = p.level().getGameTime();
        if (now < s.ready.getOrDefault(what, 0L)) return false;
        s.ready.put(what, now + cooldown);
        return true;
    }

    /** Everything is ready again. */
    static void rest(ServerPlayer p) { state(p).ready.clear(); }

    public static int waitLeft(ServerPlayer p, ResourceLocation what) {
        return (int) Math.max(0, state(p).ready.getOrDefault(what, 0L) - p.level().getGameTime());
    }

    /** Makes something wait this long, whatever it was doing (0 = ready now). */
    static void setWait(ServerPlayer p, ResourceLocation what, int ticks) { state(p).ready.put(what, p.level().getGameTime() + ticks); }

    /** So one landing only shakes the ground once. */
    static final ResourceLocation LANDING = dev.herovr.HeroVR.id("landing");

    public static Aim checkedAim(ServerPlayer p, Vec3 pos, Vec3 dir) { return checked(p, pos, dir); }

    public static void toggle(ServerPlayer p, Ability a) {
        Loadout l = Loadout.of(p);
        boolean on = !l.isOn(a);
        if (!a.canToggle(p, on)) return;
        Loadout.set(p, l.withOn(a, on));
        Net.acted(p, Side.of(p.getMainArm()), a, true);
    }

    private static ResourceLocation cooldownKey(Ability a, Side side) { return a.id.withSuffix("/" + side.ordinal()); }

    private static Aim checked(ServerPlayer p, Vec3 pos, Vec3 dir) {
        boolean ok = finite(pos) && finite(dir) && dir.lengthSqr() > 1e-6;
        double reach = 4 + 3 * p.getScale();
        if (!ok || pos.distanceToSqr(p.getEyePosition()) > reach * reach) return new Aim(p.getEyePosition(), p.getLookAngle());
        return new Aim(pos, dir.normalize());
    }

    public static boolean finite(Vec3 v) {
        return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }

    /** Called on every loadout change: let go of anything the gear no longer gives. */
    public static void gearChanged(ServerPlayer p, Loadout l) {
        State s = state(p);
        for (Side side : Side.values()) {
            Ability a = s.held[side.ordinal()];
            if (a != null && !l.provides(a, side)) {
                s.held[side.ordinal()] = null;
                Net.holding(p, side, null);
                if (a == Abilities.TELEKINESIS) TelekinesisAbility.drop(p, side);
            }
        }
    }

    /** A web line went up or down. Returns false if this player has nothing to fire it with. */
    public static boolean line(ServerPlayer p, Side side, boolean on) {
        if (on && !Loadout.of(p).provides(Abilities.WEB_SWING, side) && !Loadout.of(p).provides(Abilities.GRAPPLE, side)) return false;
        state(p).line[side.ordinal()] = on;
        if (on) Awards.give(p, "swing");
        cushion(p, 100);
        return true;
    }

    /** No fall damage, and no "flying is not enabled" kick, for this many ticks. */
    public static void cushion(ServerPlayer p, int ticks) {
        State s = state(p);
        s.safeUntil = Math.max(s.safeUntil, p.level().getGameTime() + ticks);
    }

    public static boolean cushioned(ServerPlayer p) {
        return p.level().getGameTime() <= state(p).safeUntil;
    }

    public static void tick(ServerPlayer p) {
        Symbiotes.wild(p);
        State s = state(p);
        long now = p.level().getGameTime();
        for (Side side : Side.values()) {
            int i = side.ordinal();
            Ability h = s.held[i];
            if (h != null) Upgrades.run(Upgrades.boost(p, h, side), () -> h.hold(p, side, (int) (now - s.since[i])));
            if (s.line[i]) {
                if (Loadout.of(p).item(GearSlot.wrist(side)) == null) s.line[i] = false;
                else cushion(p, 100);
            }
        }
        for (ResourceLocation id : Loadout.of(p).on()) {
            Ability a = Abilities.get(id);
            if (a != null) Upgrades.run(Upgrades.boost(p, a, Side.RIGHT), () -> a.onTick(p));
        }
        SizeAbility.tick(p);
        PerkEffects.tick(p);
        landing(p, s);
        if (now <= s.safeUntil) {
            p.fallDistance = 0;
            if (p.connection != null) ((ServerConnectionAccessor) p.connection).herovr$setAboveGroundTicks(0);
        }
    }

    /** Coming down hard with a power catching you: a hero landing. */
    private static void landing(ServerPlayer p, State s) {
        if (p.onGround() || p.isInWater() || p.isPassenger()) {
            double fell = s.top - p.getY();
            if (p.onGround() && s.powered && fell > 9 * p.getScale() && Loadout.of(p).item(GearSlot.BACK) != ModContent.JUMP_PACK.get() && ready(p, LANDING, 10)) {
                float hard = (float) Math.min(1, fell / 40);
                Shock.ring(p, p.position(), 2.5 + 2 * hard, 2 + 4 * hard, 0.35 + 0.3 * hard);
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.6f + 0.4f * hard, 0.9f);
                Net.buzz(p, 2, 0.25f, 0.5f + 0.5f * hard);
                Awards.give(p, "landing");
            }
            s.top = p.getY();
            s.powered = false;
        } else {
            s.top = Math.max(s.top, p.getY());
            s.powered = cushioned(p);
        }
    }

    public static void forget(ServerPlayer p) {
        TelekinesisAbility.forget(p);
        SetPowers.forget(p);
        Mechs.forget(p);
        HeroMeter.forget(p);
        HeroAbilities.forget(p);
        CoreAbilities.forget(p);
        Hammer.forget(p);
        BoneAbilities.forget(p);
        LightAbilities.forget(p);
        Away.forget(Abilities.AXE_THROW, p);
        Away.forget(Abilities.HAMMER_THROW, p);
        STATES.remove(p.getUUID());
    }
}
