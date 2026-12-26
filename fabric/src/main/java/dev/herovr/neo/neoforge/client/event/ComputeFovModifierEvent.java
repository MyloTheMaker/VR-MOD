package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.world.entity.player.Player;

public class ComputeFovModifierEvent extends Event {
    private final Player player;
    private float fov;
    public ComputeFovModifierEvent(Player p, float fov) { player = p; this.fov = fov; }
    public Player getPlayer() { return player; }
    public float getNewFovModifier() { return fov; }
    public void setNewFovModifier(float f) { fov = f; }
}
