package dev.herovr.neo.neoforge.common.damagesource;

import net.minecraft.world.damagesource.DamageSource;

public final class DamageContainer {
    private final DamageSource source;
    private float damage;
    public DamageContainer(DamageSource source, float damage) { this.source = source; this.damage = damage; }
    public DamageSource getSource() { return source; }
    public float getNewDamage() { return damage; }
    public void setNewDamage(float d) { damage = d; }
}
