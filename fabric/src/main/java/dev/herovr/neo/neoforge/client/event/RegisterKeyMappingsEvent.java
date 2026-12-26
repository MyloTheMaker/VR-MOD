package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

public class RegisterKeyMappingsEvent extends Event {
    public void register(KeyMapping k) { KeyBindingHelper.registerKeyBinding(k); }
}
