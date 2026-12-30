package dev.herovr.entity;

import dev.herovr.ability.LeaperAbilities;
import dev.herovr.ability.Shock;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Upgrades;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Things that hop, slide and hang about instead of flying straight: a ball of fire, a disc and a cap (ability/LeaperAbilities). The server moves them. */
public class Bouncer extends ThrowableItemProjectile {
    /** FIRE hops over the ground until it hits something, DISC slides along and turns back at walls, CAP hangs in the air and comes back. */
    public enum Kind { FIRE, DISC, CAP }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Bouncer.class, EntityDataSerializers.INT);
    private final Upgrades.Boost upgraded = Upgrades.boost();
    private final Map<Integer, Integer> hit = new HashMap<>();
    private int bounces, stopped;
    private boolean returning;

    public Bouncer(EntityType<? extends Bouncer> type, Level level) { super(type, level); }

    public static Bouncer launch(ServerPlayer p, Kind kind, ItemStack look, Vec3 from, Vec3 v) {
        Bouncer b = new Bouncer(ModContent.BOUNCER.get(), p.level());
        b.entityData.set(KIND, kind.ordinal());
        b.refreshDimensions();
        b.setOwner(p);
        b.setItem(look);
        b.setPos(from.x, from.y - b.getBbHeight() / 2, from.z);
        b.setDeltaMovement(v);
        p.level().addFreshEntity(b);
        return b;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(KIND, 0); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> d) { super.onSyncedDataUpdated(d); if (KIND.equals(d)) refreshDimensions(); }
    public Kind kind() { return Kind.values()[Math.floorMod(entityData.get(KIND), 3)]; }

    @Override public EntityDimensions getDimensions(Pose pose) { return kind() == Kind.FIRE ? EntityDimensions.fixed(0.35f, 0.35f) : EntityDimensions.fixed(0.7f, 0.3f); }
    @Override protected Item getDefaultItem() { return ModContent.HOP_FLAME.get(); }
    @Override public float maxUpStep() { return kind() == Kind.DISC ? 0.6f : 0; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    @Override
    public void tick() {
        baseTick();
        if (level().isClientSide) {
            if (kind() == Kind.FIRE) level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(), 0, 0.01, 0);
            return;
        }
        if (!(getOwner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != level()) { if (getOwner() instanceof ServerPlayer o) LeaperAbilities.back(o); discard(); return; }
        Upgrades.run(upgraded, () -> { switch (kind()) { case FIRE -> fire(p); case DISC -> disc(p); case CAP -> cap(p); } });
    }

    private Vec3 step(Vec3 v) {
        Vec3 from = position();
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        hasImpulse = true;
        return position().subtract(from);
    }

    /** Everybody it touches, but the same one only every ten ticks. */
    private Iterable<LivingEntity> touched(ServerPlayer p) {
        var all = new java.util.ArrayList<LivingEntity>();
        for (Entity e : Shock.near(p, getBoundingBox().getCenter(), 4)) {
            if (!(e instanceof LivingEntity l) || !e.getBoundingBox().inflate(0.15).intersects(getBoundingBox().expandTowards(getDeltaMovement().scale(-0.7))) || tickCount - hit.getOrDefault(e.getId(), -99) < 10) continue;
            hit.put(e.getId(), tickCount);
            all.add(l);
        }
        return all;
    }

    private void fire(ServerPlayer p) {
        Vec3 v = getDeltaMovement().add(0, -0.065, 0);
        step(v);
        for (LivingEntity e : touched(p)) {
            Shock.hurt(p, e, 5);
            e.igniteForSeconds(5);
            pop();
            return;
        }
        if (isInWater() || horizontalCollision || tickCount > 90) { pop(); return; }
        if (onGround()) {
            if (++bounces > 9) { pop(); return; }
            setDeltaMovement(v.x, 0.36, v.z);
            playSound(SoundEvents.SLIME_BLOCK_STEP, 0.35f, 1.9f);
        } else setDeltaMovement(v.x, verticalCollision ? 0 : v.y, v.z);
    }

    private void pop() {
        ((ServerLevel) level()).sendParticles(isInWater() ? ParticleTypes.CLOUD : ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(), 12, 0.1, 0.1, 0.1, 0.06);
        playSound(SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.7f);
        discard();
    }

    private void disc(ServerPlayer p) {
        Vec3 v = getDeltaMovement().add(0, -0.08, 0), went = step(v);
        double x = v.x, z = v.z;
        if (horizontalCollision) {
            boolean ax = Math.abs(went.x) < Math.abs(v.x) * 0.6, az = Math.abs(went.z) < Math.abs(v.z) * 0.6;
            if (ax) x = -x;
            if (az) z = -z;
            playSound(SoundEvents.SHIELD_BLOCK, 0.7f, 1.8f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.2, getZ(), 6, 0.1, 0.1, 0.1, 0.2);
            hit.clear();
            if (++bounces > 14) { gone(); return; }
        }
        setDeltaMovement(x, onGround() ? 0 : v.y, z);
        for (LivingEntity e : touched(p)) {
            Shock.hurt(p, e, 7);
            Shock.shove(e, new Vec3(x, 0, z).scale(0.7).add(0, 0.4, 0));
            playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.4f);
        }
        if (tickCount > 10 && spring(0.68)) { gone(); return; } // jumped on
        if (tickCount > 200) gone();
    }

    private void gone() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 8, 0.2, 0.1, 0.2, 0.02);
        discard();
    }

    /** Whoever comes down on it goes up again. */
    private boolean spring(double up) {
        boolean any = false;
        for (ServerPlayer o : ((ServerLevel) level()).players()) {
            if (o.isSpectator() || !LeaperAbilities.falling(o) || !o.getBoundingBox().expandTowards(0, -0.5, 0).intersects(getBoundingBox().inflate(0.3, 0.2, 0.3)) || o.getY() < getY() - 0.6) continue;
            LeaperAbilities.hop(o, up);
            playSound(SoundEvents.SLIME_BLOCK_FALL, 1f, 1.7f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 8, 0.3, 0, 0.3, 0.03);
            any = true;
        }
        return any;
    }

    private void cap(ServerPlayer p) {
        for (LivingEntity e : touched(p)) { Shock.hurt(p, e, 5); Shock.shove(e, away(e)); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.7f); }
        if (returning) {
            noPhysics = true;
            Vec3 to = p.getEyePosition().add(0, 0.2, 0).subtract(position());
            if (to.length() < 1.3) {
                LeaperAbilities.back(p);
                playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.8f, 1.5f);
                discard();
                return;
            }
            step(to.normalize().scale(Math.min(to.length(), 1.3 + tickCount * 0.01)));
            return;
        }
        Vec3 v = getDeltaMovement();
        if (stopped == 0) {
            step(v);
            v = horizontalCollision || verticalCollision ? Vec3.ZERO : v.scale(tickCount < 7 ? 1 : 0.6);
            setDeltaMovement(v);
            if (v.length() < 0.1) { stopped = 1; setDeltaMovement(Vec3.ZERO); }
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        if (spring(1.02) || ++stopped > 60) returning = true;
        if (tickCount % 6 == 0) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.2f, 1.9f);
    }

    private Vec3 away(Entity e) { Vec3 o = e.position().subtract(position()); return new Vec3(o.x, 0, o.z).normalize().scale(0.35).add(0, 0.3, 0); }
}
