package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;

public class ClientPlayerNetworkEvent extends Event {
    private ClientPlayerNetworkEvent() {}
    public static final class LoggingOut extends ClientPlayerNetworkEvent {}
    public static final class Clone extends ClientPlayerNetworkEvent {}
}
