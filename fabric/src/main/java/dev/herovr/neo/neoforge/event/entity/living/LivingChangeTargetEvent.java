package dev.herovr.neo.neoforge.event.entity.living;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.world.entity.LivingEntity;

public class LivingChangeTargetEvent extends Event {
    private final LivingEntity entity;
    private final LivingEntity target;
    public LivingEntity getNewAboutToBeSetTarget() { return target; }
    public LivingChangeTargetEvent(LivingEntity e, LivingEntity t) { entity = e; target = t; }
    public LivingEntity getEntity() { return entity; }
}
