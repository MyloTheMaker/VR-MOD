package dev.herovr.neo.neoforge.event.tick;

import dev.herovr.neo.bus.api.Event;

public class ServerTickEvent extends Event {
    private ServerTickEvent() {}
    public static final class Post extends ServerTickEvent {}
}
