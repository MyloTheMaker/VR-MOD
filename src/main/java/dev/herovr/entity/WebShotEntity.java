package dev.herovr.entity;

import dev.herovr.gear.ModContent;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A glob of web. */
public class WebShotEntity extends ThrowableItemProjectile {
    public WebShotEntity(EntityType<? extends WebShotEntity> type, Level level) { super(type, level); }
    public WebShotEntity(LivingEntity owner, Level level) { super(ModContent.WEB_SHOT.get(), owner, level); }

    @Override protected Item getDefaultItem() { return Items.COBWEB; }
    @Override protected double getDefaultGravity() { return 0.012; }

    private final dev.herovr.gear.Upgrades.Boost upgraded = dev.herovr.gear.Upgrades.boost();
    @Override public void tick() { if (level().isClientSide) move(); else dev.herovr.gear.Upgrades.run(upgraded, this::move); }

    private void move() {
        super.tick();
        if (!level().isClientSide && tickCount > 60) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide) return;
        hit.getEntity().hurt(damageSources().thrown(this, getOwner()), 2f * dev.herovr.gear.Upgrades.power());
        if (getOwner() instanceof net.minecraft.server.level.ServerPlayer p) dev.herovr.ability.PerkEffects.hit(p, hit.getEntity(), 2 * dev.herovr.gear.Upgrades.power());
        if (hit.getEntity() instanceof LivingEntity e) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 5), getOwner());
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1), getOwner());
            e.setDeltaMovement(e.getDeltaMovement().multiply(0.1, 1, 0.1));
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel s) {
            s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), getX(), getY(), getZ(), 14, 0.2, 0.2, 0.2, 0.05);
            playSound(SoundEvents.SLIME_BLOCK_PLACE, 0.8f, 1.6f);
            discard();
        }
    }
}
