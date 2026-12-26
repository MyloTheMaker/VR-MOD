package dev.herovr.neo.neoforge.event.tick;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.world.entity.player.Player;

public class PlayerTickEvent extends Event {
    private final Player player;
    private PlayerTickEvent(Player p) { player = p; }
    public Player getEntity() { return player; }
    public static final class Post extends PlayerTickEvent { public Post(Player p) { super(p); } }
}
