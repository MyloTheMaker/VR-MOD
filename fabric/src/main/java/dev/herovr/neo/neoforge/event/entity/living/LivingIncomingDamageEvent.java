package dev.herovr.neo.neoforge.event.entity.living;

import dev.herovr.neo.bus.api.Event;
import dev.herovr.neo.neoforge.common.damagesource.DamageContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public class LivingIncomingDamageEvent extends Event {
    private final LivingEntity entity;
    private final DamageContainer damage;
    public DamageSource getSource() { return damage.getSource(); }
    public float getAmount() { return damage.getNewDamage(); }
    public void setAmount(float a) { damage.setNewDamage(a); }
    public LivingIncomingDamageEvent(LivingEntity e, DamageContainer d) { entity = e; damage = d; }
    public LivingEntity getEntity() { return entity; }
}
