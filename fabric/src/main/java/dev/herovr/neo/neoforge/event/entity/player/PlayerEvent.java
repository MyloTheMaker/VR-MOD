package dev.herovr.neo.neoforge.event.entity.player;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public class PlayerEvent extends Event {
    private final Player player;
    private PlayerEvent(Player p) { player = p; }
    public Player getEntity() { return player; }
    public static final class PlayerLoggedInEvent extends PlayerEvent { public PlayerLoggedInEvent(Player p) { super(p); } }
    public static final class PlayerLoggedOutEvent extends PlayerEvent { public PlayerLoggedOutEvent(Player p) { super(p); } }
    public static final class PlayerRespawnEvent extends PlayerEvent { public PlayerRespawnEvent(Player p) { super(p); } }
    public static final class NameFormat extends PlayerEvent {
        private Component name;
        public NameFormat(Player p, Component name) { super(p); this.name = name; }
        public Component getDisplayname() { return name; }
        public void setDisplayname(Component c) { name = c; }
    }
}
