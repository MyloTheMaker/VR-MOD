package dev.herovr.entity;

import dev.herovr.gear.ModContent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** The Fire Bolt spell: a small explosion that never breaks or burns blocks. */
public class FireBoltEntity extends ThrowableItemProjectile {
    public FireBoltEntity(EntityType<? extends FireBoltEntity> type, Level level) { super(type, level); }
    public FireBoltEntity(LivingEntity owner, Level level) { super(ModContent.FIRE_BOLT.get(), owner, level); }

    /** What else goes off where it lands. */
    @javax.annotation.Nullable public java.util.function.Consumer<net.minecraft.world.phys.Vec3> landed;

    @Override protected Item getDefaultItem() { return Items.FIRE_CHARGE; }
    @Override protected double getDefaultGravity() { return 0; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(), 0, 0, 0);
        else if (tickCount > 60) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide) return;
        hit.getEntity().hurt(damageSources().thrown(this, getOwner()), 6f);
        hit.getEntity().igniteForSeconds(4);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level().isClientSide) return;
        level().explode(this, getX(), getY(), getZ(), 1.4f, false, Level.ExplosionInteraction.NONE);
        if (landed != null) landed.accept(hit.getLocation());
        discard();
    }
}
