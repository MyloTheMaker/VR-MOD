package dev.herovr.client;

import dev.herovr.ability.Ability;
import dev.herovr.gear.Side;
import net.minecraft.client.player.LocalPlayer;

/** The client half of an ability. By default it just tells the server about the button; override it for powers that move you. */
public interface ClientAbility {
    ClientAbility DEFAULT = new ClientAbility() {};

    default void press(LocalPlayer p, Side side, Ability a) {
        PowerInput.send(p, side, a, true);
        VRClient.rumble(side, 0.04f, 0.6f);
    }

    /** Every tick while the button is held (for TAP abilities too). */
    default void tick(LocalPlayer p, Side side, Ability a) {}

    default void release(LocalPlayer p, Side side, Ability a) {
        if (a.kind == Ability.Kind.HOLD) {
            PowerInput.send(p, side, a, false);
            VRClient.rumble(side, 0.06f, 0.8f);
        }
    }
}
