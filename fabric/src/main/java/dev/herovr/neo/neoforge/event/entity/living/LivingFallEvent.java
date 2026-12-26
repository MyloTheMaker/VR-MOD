package dev.herovr.neo.neoforge.event.entity.living;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.world.entity.LivingEntity;

public class LivingFallEvent extends Event {
    private final LivingEntity entity;
    public LivingFallEvent(LivingEntity e) { entity = e; }
    public LivingEntity getEntity() { return entity; }
}
