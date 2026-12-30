package dev.herovr;

import dev.herovr.ability.Ability;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Later;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.SetPowers;
import dev.herovr.ability.ShieldBlock;
import dev.herovr.gear.DangerSense;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.GearSlot;
import dev.herovr.magic.Spells;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        SetPowers.tick(p);
        PowerServer.tick(p);
        DangerSense.tick(p);
        Spells.tick(p);
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && (PowerServer.cushioned(p) || Loadout.of(p).item(GearSlot.BACK) != null)) e.setCanceled(true); // everything for the back catches you
    }

    /** The arm shield: hold it up towards whatever is hitting you. */
    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent e) {
        if (dev.herovr.ability.Shadowed.spared(e)) e.setCanceled(true);
        else if (e.getEntity() instanceof ServerPlayer p && ShieldBlock.blocks(p, e.getSource())) e.setCanceled(true);
        else SetPowers.hurt(e);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) { SetPowers.target(e); }

    /** On both sides. */
    @SubscribeEvent
    public static void shadows(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre e) { dev.herovr.ability.Shadowed.tick(e); dev.herovr.ability.ChronoAbilities.tick(e); dev.herovr.ability.Infected.tick(e.getEntity()); dev.herovr.ability.Hammer.item(e.getEntity()); }

    @SubscribeEvent
    public static void chickens(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) { dev.herovr.ability.SpellEffects.unchicken(e.getEntity()); }

    /** The Phoenix spell. */
    @SubscribeEvent
    public static void death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && dev.herovr.ability.SpellEffects.rise(p)) e.setCanceled(true);
        else { dev.herovr.ability.Symbiotes.died(e.getEntity()); dev.herovr.ability.LeaperAbilities.beaten(e.getEntity(), e.getSource().getEntity()); }
    }

    @SubscribeEvent
    public static void later(ServerTickEvent.Post e) { Later.tick(); }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { Later.clear(); dev.herovr.ability.ChronoAbilities.clear(); }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Loadout.fixSlots(p);
        Loadout l = Loadout.of(p), clean = l;
        // things that were mid-flight when they left
        for (var id : l.on()) {
            Ability a = Abilities.get(id);
            if (a != null && a.kind != Ability.Kind.TOGGLE) clean = clean.withOn(a, false);
        }
        if (clean != l) Loadout.set(p, clean);
        p.refreshDisplayName();
    }

    /** A respawned player is a new one to the game: don't let it hold on to the old name. */
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) { e.getEntity().refreshDisplayName(); }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            PowerServer.forget(p);
            DangerSense.forget(p);
            Spells.forget(p);
        }
    }
}
