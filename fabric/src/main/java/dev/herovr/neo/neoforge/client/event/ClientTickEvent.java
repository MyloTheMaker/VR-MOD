package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;

public class ClientTickEvent extends Event {
    private ClientTickEvent() {}
    public static final class Pre extends ClientTickEvent {}
    public static final class Post extends ClientTickEvent {}
}
