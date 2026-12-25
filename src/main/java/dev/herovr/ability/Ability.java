package dev.herovr.ability;

import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * One power. Override what you need; everything here runs on the server. Powers that move the player themselves
 * (swinging, flying) also get a client half: see ClientAbilities.
 */
public class Ability {
    /** HOLD: does something while the button is down or when it's let go. TAP: once per press. TOGGLE: on/off from the wheel. */
    public enum Kind { HOLD, TAP, TOGGLE }

    public final ResourceLocation id;
    public final Kind kind;
    /** Whether a hand fires it (and the wheel puts it on that hand). Toggles aren't handed. */
    public final boolean handed;
    /** Ticks between uses. */
    public final int cooldown;

    public Ability(ResourceLocation id, Kind kind, int cooldown) {
        this.id = id;
        this.kind = kind;
        this.handed = kind != Kind.TOGGLE;
        this.cooldown = cooldown;
    }

    /** Ticks between uses for this player: a full Stardust set and a surge are quicker. */
    public int wait(net.minecraft.world.entity.player.Player p) { return Math.round(cooldown * (dev.herovr.gear.GearSet.STARDUST.worn(p) ? 0.65f : 1) * (HeroMeter.surging(p) ? 0.5f : 1)); }

    /** Button pressed (HOLD and TAP). */
    public void start(ServerPlayer p, Side side, Aim aim) {}
    /** Every tick while a HOLD ability's button is down. */
    public void hold(ServerPlayer p, Side side, int ticks) {}
    /** A HOLD ability's button let go after this many ticks. */
    public void release(ServerPlayer p, Side side, Aim aim, int ticks) {}
    /** Switched on or off (also off when the gear comes off). */
    public void toggled(ServerPlayer p, boolean on) {}
    /** Every tick while it is on. */
    public void onTick(ServerPlayer p) {}
    /** Can it be switched to this state now? Say why not yourself. */
    public boolean canToggle(ServerPlayer p, boolean on) { return true; }

    /** HOLD only: should your hand's position keep being sent while it's held? (See PowerServer.aim.) */
    public boolean tracked() { return false; }

    public Component displayName() { return Component.translatable("ability." + id.getNamespace() + "." + id.getPath()); }
    public Component description() { return Component.translatable("ability." + id.getNamespace() + "." + id.getPath() + ".desc"); }
    public ResourceLocation icon() { return id.withPath(s -> "textures/ability/" + s + ".png"); }
}
