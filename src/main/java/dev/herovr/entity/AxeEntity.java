package dev.herovr.entity;

import dev.herovr.ability.AxeAbilities;
import dev.herovr.ability.Shock;
import dev.herovr.cosmic.Core;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.VR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** The Skysplitter on its way. It goes through people, sticks in the first wall, crackles there and comes when called (or after eight seconds). */
public class AxeEntity extends ThrowableItemProjectile {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> STUCK = net.minecraft.network.syncher.SynchedEntityData.defineId(AxeEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private final Set<Integer> hit = new HashSet<>();
    private boolean returning;
    private int stuck;

    public AxeEntity(EntityType<? extends AxeEntity> type, Level level) { super(type, level); }
    public AxeEntity(LivingEntity owner, Level level) { super(ModContent.THROWN_AXE.get(), owner, level); }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(STUCK, false); }
    @Override protected Item getDefaultItem() { return ModContent.STORM_AXE.get(); }
    @Override protected double getDefaultGravity() { return 0; }
    public boolean stuck() { return entityData.get(STUCK); }

    public void call() {
        if (returning) return;
        returning = true;
        hit.clear(); // the way back counts too
        entityData.set(STUCK, false);
    }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel l)) { if (!stuck()) super.tick(); return; }
        if (!(getOwner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != level()) {
            if (getOwner() instanceof ServerPlayer p) AxeAbilities.back(p);
            discard();
            return;
        }
        if (tickCount > 30 && !stuck() || stuck > 160 || distanceToSqr(p) > 120 * 120) call();
        if (stuck()) {
            setDeltaMovement(Vec3.ZERO);
            if (++stuck % 20 == 0) {
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 14, 0.4, 0.4, 0.4, 0.4);
                for (Entity e : Shock.near(p, position(), 3.5)) if (e instanceof LivingEntity) Shock.hurt(p, e, 3);
                playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 0.4f, 1.8f);
            }
            baseTick();
            return;
        }
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 2, 0.15, 0.15, 0.15, 0.1);
        if (returning) {
            Side side = side(p);
            Vec3 to = VR.aim(p, side).pos().subtract(position());
            for (Entity e : Shock.near(p, position(), 1.6)) if (e instanceof LivingEntity && hit.add(e.getId())) { Shock.hurt(p, e, 9); Shock.shove(e, to.normalize().scale(0.5).add(0, 0.3, 0)); }
            if (to.length() < 2.4) {
                AxeAbilities.back(p);
                dev.herovr.gear.Awards.give(p, "axe");
                Net.buzz(p, side.ordinal(), 0.25f, 1f);
                p.level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RETURN, p.getSoundSource(), 1f, 1.2f);
                p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, p.getSoundSource(), 0.25f, 1.6f);
                discard();
                return;
            }
            setDeltaMovement(to.normalize().scale(Math.min(to.length(), 2.2)));
            hasImpulse = true;
        }
        super.tick();
    }

    private static Side side(ServerPlayer p) {
        for (Side s : Side.values()) if (dev.herovr.gear.Loadout.of(p).gear(dev.herovr.gear.GearSlot.wrist(s)).is(ModContent.STORM_AXE.get())) return s;
        return Side.RIGHT;
    }

    @Override protected boolean canHitEntity(Entity e) { return !returning && e != getOwner() && !hit.contains(e.getId()) && super.canHitEntity(e); }

    @Override
    protected void onHitEntity(EntityHitResult h) {
        super.onHitEntity(h);
        if (!(getOwner() instanceof ServerPlayer p) || !hit.add(h.getEntity().getId())) return;
        Shock.hurt(p, h.getEntity(), 13);
        Shock.shove(h.getEntity(), getDeltaMovement().normalize().scale(0.5).add(0, 0.25, 0));
        playSound(SoundEvents.TRIDENT_HIT, 1f, 0.7f);
        if (hit.size() == 1) bang(p, h.getEntity().position());
    }

    @Override
    protected void onHitBlock(BlockHitResult h) {
        super.onHitBlock(h);
        if (level().isClientSide || returning || !(getOwner() instanceof ServerPlayer p)) return;
        setPos(h.getLocation().subtract(getDeltaMovement().normalize().scale(0.15)));
        entityData.set(STUCK, true);
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.TRIDENT_HIT_GROUND, 1.2f, 0.6f);
        if (hit.isEmpty()) bang(p, h.getLocation());
    }

    private void bang(ServerPlayer p, Vec3 at) {
        AxeAbilities.lightning(p, at, 2.6, 7);
        Core c = AxeAbilities.core(getItem());
        if (c != null) AxeAbilities.touch(p, c, at);
    }
}
