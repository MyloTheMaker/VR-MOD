package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.client.DeltaTracker;

public class RenderFrameEvent extends Event {
    private final DeltaTracker time;
    private RenderFrameEvent(DeltaTracker t) { time = t; }
    public DeltaTracker getPartialTick() { return time; }
    public static final class Pre extends RenderFrameEvent { public Pre(DeltaTracker t) { super(t); } }
}
