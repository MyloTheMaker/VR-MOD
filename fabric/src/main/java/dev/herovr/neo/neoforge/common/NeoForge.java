package dev.herovr.neo.neoforge.common;

import dev.herovr.neo.bus.api.IEventBus;

public final class NeoForge {
    private NeoForge() {}
    public static final IEventBus EVENT_BUS = new IEventBus();
}
