package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;

public class InputEvent extends Event {
    private InputEvent() {}
    public static final class InteractionKeyMappingTriggered extends InputEvent {
        private final boolean use;
        public InteractionKeyMappingTriggered(boolean use) { this.use = use; }
        public boolean isUseItem() { return use; }
        public boolean isAttack() { return !use; }
        /** Canceled ones never swing here. */
        public void setSwingHand(boolean swing) {}
    }
}
