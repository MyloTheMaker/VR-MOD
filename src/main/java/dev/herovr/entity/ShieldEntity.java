package dev.herovr.entity;

import dev.herovr.ability.ShieldReturn;
import dev.herovr.gear.ModContent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** The thrown shield: bounces off walls, skips from enemy to enemy, then flies home. */
public class ShieldEntity extends ThrowableItemProjectile {
    private static final double SPEED = 1.7;
    private int bounces = 4;
    private boolean mk2() { return dev.herovr.gear.Upgrades.is(getItem()); }
    private double speed() { return mk2() ? 2.3 : SPEED; }
    @Override public void setItem(net.minecraft.world.item.ItemStack s) { super.setItem(s); if (mk2()) bounces = 8; }
    private boolean returning;
    private final Set<Integer> hit = new HashSet<>();

    public ShieldEntity(EntityType<? extends ShieldEntity> type, Level level) { super(type, level); }
    public ShieldEntity(LivingEntity owner, Level level) { super(ModContent.THROWN_SHIELD.get(), owner, level); }

    @Override protected Item getDefaultItem() { return ModContent.SHIELD.get(); }
    @Override protected double getDefaultGravity() { return 0; }

    private final dev.herovr.gear.Upgrades.Boost upgraded = dev.herovr.gear.Upgrades.boost();
    @Override public void tick() { if (level().isClientSide) move(); else dev.herovr.gear.Upgrades.run(upgraded, this::move); }

    private void move() {
        if (!level().isClientSide) {
            Entity owner = getOwner();
            if (!(owner instanceof ServerPlayer p) || !p.isAlive() || p.level() != level() || tickCount > 160) {
                if (owner instanceof ServerPlayer p) ShieldReturn.to(p);
                discard();
                return;
            }
            if (tickCount > (mk2() ? 44 : 24)) returning = true;
            if (returning) {
                // to the arm it lives on, wherever that is
                dev.herovr.gear.Side side = dev.herovr.gear.Loadout.of(p).shieldSide();
                Vec3 to = dev.herovr.vr.VR.aim(p, side == null ? dev.herovr.gear.Side.RIGHT : side).pos().subtract(position());
                if (to.length() < 1.8) {
                    ShieldReturn.to(p);
                    dev.herovr.gear.Awards.give(p, "catch");
                    if (side != null) dev.herovr.net.Net.buzz(p, side.ordinal(), 0.2f, 1f);
                    p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, p.getSoundSource(), 0.7f, 1.5f);
                    discard();
                    return;
                }
                setDeltaMovement(to.normalize().scale(Math.min(to.length(), speed() + tickCount * 0.01)));
            }
        }
        super.tick();
    }

    /** On the way home it goes through walls and creatures, so it always gets back. */
    @Override
    protected boolean canHitEntity(Entity e) {
        return !returning && e != getOwner() && !hit.contains(e.getId()) && super.canHitEntity(e);
    }

    @Override
    protected void onHitBlock(BlockHitResult h) {
        super.onHitBlock(h);
        if (level().isClientSide || returning) return;
        Vec3 v = getDeltaMovement();
        Vec3 n = Vec3.atLowerCornerOf(h.getDirection().getNormal());
        Vec3 out = v.subtract(n.scale(2 * v.dot(n)));
        setPos(h.getLocation().add(n.scale(0.3)));
        playSound(SoundEvents.SHIELD_BLOCK, 0.9f, 1.4f);
        bounce(out);
    }

    @Override
    protected void onHitEntity(EntityHitResult h) {
        super.onHitEntity(h);
        if (level().isClientSide) return;
        Entity e = h.getEntity();
        hit.add(e.getId());
        float hard = (mk2() ? 8.5f : 7f) * dev.herovr.gear.Upgrades.power();
        e.hurt(damageSources().thrown(this, getOwner()), hard);
        if (getOwner() instanceof ServerPlayer p) dev.herovr.ability.PerkEffects.hit(p, e, hard);
        playSound(SoundEvents.SHIELD_BLOCK, 1f, 1.1f);
        bounce(null);
    }

    private void bounce(Vec3 out) {
        if (--bounces < 0) { returning = true; return; }
        // it likes to find the next enemy
        LivingEntity next = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(mk2() ? 18 : 12),
                e -> e instanceof Enemy && e.isAlive() && !hit.contains(e.getId()) && e.hasLineOfSight(this))
            .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (next != null) setDeltaMovement(next.getBoundingBox().getCenter().subtract(position()).normalize().scale(speed()));
        else if (out != null) setDeltaMovement(out.normalize().scale(speed()));
        else returning = true;
        hasImpulse = true;
    }
}
