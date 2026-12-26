package dev.herovr.neo.neoforge.event.entity.living;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public class LivingDeathEvent extends Event {
    private final LivingEntity entity;
    private final DamageSource source;
    public DamageSource getSource() { return source; }
    public LivingDeathEvent(LivingEntity e, DamageSource s) { entity = e; source = s; }
    public LivingEntity getEntity() { return entity; }
}
