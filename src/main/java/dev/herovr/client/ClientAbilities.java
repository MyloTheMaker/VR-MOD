package dev.herovr.client;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.magic.Drawing;
import dev.herovr.client.swing.Swing;
import dev.herovr.gear.Side;
import net.minecraft.client.player.LocalPlayer;

import java.util.HashMap;
import java.util.Map;

/** Which abilities have a client half of their own. */
public final class ClientAbilities {
    private ClientAbilities() {}

    private static final Map<Ability, ClientAbility> ALL = new HashMap<>();

    static {
        register(Abilities.WEB_SWING, new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) { Swing.fire(p, side); PowerInput.send(p, side, a, true); }
            @Override public void release(LocalPlayer p, Side side, Ability a) { Swing.letGo(p, side); PowerInput.send(p, side, a, false); }
        });
        register(Abilities.WEB_ZIP, new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) { Swing.zip(p, side); PowerInput.send(p, side, a, true); }
            @Override public void release(LocalPlayer p, Side side, Ability a) { Swing.letGo(p, side); }
        });
        register(Abilities.GRAPPLE, new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) { Swing.zip(p, side); PowerInput.send(p, side, a, true); }
            @Override public void release(LocalPlayer p, Side side, Ability a) { Swing.letGo(p, side); }
        });
        register(Abilities.WAYPOINT, Moves.instant(dev.herovr.client.holo.Waypoints::press));
        register(Abilities.SONIC_DASH, Moves.instant((p, side) -> Moves.boost(p, 2.7)));
        register(Abilities.KICKFLIP, Moves.instant((p, side) -> Moves.kickflip(p)));
        register(Abilities.POUNCE, Moves.instant((p, side) -> Moves.pounce(p)));
        register(Abilities.SLINGSHOT, new ClientAbility() {
            private int held;
            @Override public void press(LocalPlayer p, Side side, Ability a) { held = 0; ClientAbility.super.press(p, side, a); }
            @Override public void tick(LocalPlayer p, Side side, Ability a) { held++; if (p.onGround()) p.setDeltaMovement(p.getDeltaMovement().multiply(0.5, 1, 0.5)); }
            @Override public void release(LocalPlayer p, Side side, Ability a) { ClientAbility.super.release(p, side, a); Moves.sling(p, Math.min(1, held / 24f)); }
        });
        register(Abilities.CAST, new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) { Drawing.start(p, side); PowerInput.send(p, side, a, true); }
            @Override public void tick(LocalPlayer p, Side side, Ability a) { Drawing.tick(p, side); }
            @Override public void release(LocalPlayer p, Side side, Ability a) { Drawing.finish(p, side); PowerInput.send(p, side, a, false); }
        });
        register(Abilities.READ_TOME, new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) { net.minecraft.client.Minecraft.getInstance().setScreen(new dev.herovr.client.magic.TomeScreen()); }
        });
        register(Abilities.SHIELD_CHARGE, Moves.instant((p, side) -> Moves.charge(p)));
        register(Abilities.GROUND_POUND, Moves.instant((p, side) -> Moves.pound(p)));
        register(Abilities.QUICK_DODGE, Moves.instant((p, side) -> Moves.dodge(p)));
        register(Abilities.VOLT_DASH, Moves.instant(Moves::dash));
        register(Abilities.ROCKET_LEAP, Moves.instant((p, side) -> Moves.leap(p)));
        register(Abilities.AFTERBURNER, Moves.instant((p, side) -> Moves.burn(p)));
        register(Abilities.WHIRL_UP, Moves.instant((p, side) -> Moves.whirl(p)));
        register(Abilities.UPDRAFT, Moves.instant((p, side) -> Moves.updraft(p)));
        register(Abilities.WATER_JET, new ClientAbility() {
            @Override public void tick(LocalPlayer p, Side side, Ability a) { Moves.jet(p, side); }
        });
        register(Abilities.REPULSOR_THRUST, new ClientAbility() {
            @Override public void tick(LocalPlayer p, Side side, Ability a) { Flight.thrust(p, side); }
        });
        register(Abilities.AXE_RIDE, new ClientAbility() {
            @Override public void tick(LocalPlayer p, Side side, Ability a) { Flight.ride(p, side); }
        });
        register(Abilities.REPULSOR_BLAST, new ClientAbility() {
            private final int[] held = new int[2];

            @Override
            public void press(LocalPlayer p, Side side, Ability a) {
                held[side.ordinal()] = 0;
                ClientAbility.super.press(p, side, a);
            }

            @Override
            public void tick(LocalPlayer p, Side side, Ability a) {
                float charge = Math.min(1, ++held[side.ordinal()] / 20f);
                VRClient.rumble(side, 0.05f, 0.1f + 0.3f * charge);
            }

            @Override
            public void release(LocalPlayer p, Side side, Ability a) {
                ClientAbility.super.release(p, side, a);
                Flight.recoil(p, side, Math.min(1, held[side.ordinal()] / 20f));
            }
        });
    }

    public static void register(Ability a, ClientAbility c) { ALL.put(a, c); }

    public static ClientAbility of(Ability a) { return ALL.getOrDefault(a, ClientAbility.DEFAULT); }
}
