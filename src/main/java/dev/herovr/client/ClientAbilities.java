package dev.herovr.client;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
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
            @Override public void press(LocalPlayer p, Side side, Ability a) { Swing.fire(p, side); }
            @Override public void release(LocalPlayer p, Side side, Ability a) { Swing.letGo(p, side); }
        });
        register(Abilities.WEB_ZIP, new ClientAbility() {
            @Override public void press(LocalPlayer p, Side side, Ability a) { Swing.zip(p, side); }
        });
        register(Abilities.REPULSOR_THRUST, new ClientAbility() {
            @Override public void tick(LocalPlayer p, Side side, Ability a) { Flight.thrust(p, side); }
        });
        register(Abilities.REPULSOR_BLAST, new ClientAbility() {
            @Override public void tick(LocalPlayer p, Side side, Ability a) { VRClient.rumble(side, 0.05f, 0.25f); }
        });
    }

    public static void register(Ability a, ClientAbility c) { ALL.put(a, c); }

    public static ClientAbility of(Ability a) { return ALL.getOrDefault(a, ClientAbility.DEFAULT); }
}
