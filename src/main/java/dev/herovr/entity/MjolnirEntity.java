package dev.herovr.entity;

import dev.herovr.ability.Abilities;
import dev.herovr.ability.Away;
import dev.herovr.ability.Hammer;
import dev.herovr.ability.Shock;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.norse.HammerWorld;
import dev.herovr.vr.VR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Mjölnir when nobody holds it. While it's thrown (FLY, WAIT, BACK) this is only what you see: it still belongs to its
 * thrower's loadout. Lying in the world (REST) and answering a call (CALLED) it's the real thing, and gets saved.
 */
public class MjolnirEntity extends ThrowableItemProjectile {
    public static final byte FLY = 0, WAIT = 1, BACK = 2, REST = 3, CALLED = 4;
    private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.BYTE);
    private final Set<Integer> hit = new HashSet<>();
    private int age, serial = -1, target = -1;
    private long mine = -1;
    private Side side = Side.RIGHT;
    private final dev.herovr.gear.Upgrades.Boost upgraded = dev.herovr.gear.Upgrades.boost();
    private java.util.UUID thrower;
    /** Who threw it, or null for the real one that nobody has. */
    public java.util.UUID thrower() { return real() ? null : thrower; }

    public MjolnirEntity(EntityType<? extends MjolnirEntity> type, Level level) { super(type, level); mode(REST); }

    public static MjolnirEntity thrown(ServerPlayer p, Side side, Entity target) {
        MjolnirEntity e = new MjolnirEntity(ModContent.MJOLNIR_ENTITY.get(), p.level());
        e.setOwner(p);
        e.mode(FLY);
        e.side = side;
        e.target = target == null ? -1 : target.getId();
        e.thrower = p.getUUID();
        return e;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(MODE, REST); }
    @Override protected Item getDefaultItem() { return ModContent.MJOLNIR.get(); }
    @Override protected double getDefaultGravity() { return 0; }
    public byte mode() { return entityData.get(MODE); }
    private void mode(byte m) { entityData.set(MODE, m); age = 0; }
    /** Is it the real thing, not just one that was thrown? */
    public boolean real() { return mode() >= REST; }
    public boolean lies() { return mode() == REST || mode() == WAIT; }

    @Override public boolean shouldBeSaved() { return real() && super.shouldBeSaved(); }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.putLong("herovr_serial", mine); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); if (t.contains("herovr_serial")) mine = t.getLong("herovr_serial"); mode(REST); }

    @Override public boolean isPickable() { return mode() == REST; }
    @Override public boolean hurt(DamageSource s, float amount) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isPushedByFluid() { return false; }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (mode() != REST) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!Hammer.worthy(p)) { Hammer.heavy(p); return InteractionResult.CONSUME; }
        if (Hammer.lift(p, getItem(), VR.sideOf(p, hand))) discard();
        return InteractionResult.CONSUME;
    }

    /** Where it landed before. */
    public void rests() { mode(WAIT); setDeltaMovement(Vec3.ZERO); }

    /** From its thrower, or from anyone worthy while it lies around. */
    public void call(ServerPlayer p, Side to) {
        if (mode() == BACK || mode() == CALLED) return;
        side = to;
        hit.clear();
        if (real()) setOwner(p);
        mode(real() ? CALLED : BACK);
        setDeltaMovement(0, 0.6, 0);
        playSound(SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.5f, 0.8f);
    }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel l)) { if (lies()) baseTick(); else super.tick(); return; }
        age++;
        switch (mode()) {
            case REST -> rest(l);
            case CALLED -> {
                if (getOwner() instanceof ServerPlayer p && p.isAlive() && p.level() == l && Hammer.worthy(p) && age < 400) fly(l, p, true);
                else { setOwner(null); mode(REST); }
            }
            default -> dev.herovr.gear.Upgrades.run(upgraded, () -> away(l));
        }
    }

    /** Thrown: on it goes until it hits a wall or the ground, and there it lies until it's called. */
    private void away(ServerLevel l) {
        ServerPlayer p = Away.thrower(getOwner(), thrower, l);
        if (p == null || Hammer.side(p) == null || !Loadout.of(p).isOn(Abilities.HAMMER_THROW)) { discard(); return; }
        if (getOwner() != p) setOwner(p);
        boolean near = p.isAlive() && p.level() == l;
        if (age % 10 == 0) Away.seen(Abilities.HAMMER_THROW, p, this, mode() == WAIT);
        if (mode() == BACK && !near || mode() != BACK && Away.leaves(l, this)) { // out of sight, until it's called
            Away.seen(Abilities.HAMMER_THROW, p, this, false);
            discard();
        } else if (mode() == BACK) fly(l, p, false);
        else if (mode() == WAIT) {
            fall();
            if (age % 10 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.4, getZ(), 4, 0.3, 0.3, 0.3, 0.2);
        } else {
            Entity t = target < 0 ? null : l.getEntity(target);
            if (t != null && t.isAlive() && !hit.contains(target) && age < 40) { // it doesn't miss
                Vec3 to = t.getBoundingBox().getCenter().subtract(position());
                double v = getDeltaMovement().length();
                setDeltaMovement(getDeltaMovement().normalize().lerp(to.normalize(), 0.35).normalize().scale(v));
                hasImpulse = true;
            }
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 3, 0.15, 0.15, 0.15, 0.1);
            Vec3 v = getDeltaMovement();
            super.tick();
            if (mode() == FLY && !isRemoved()) setDeltaMovement(v); // nothing slows it down
        }
    }

    /** Lying there. The first time it looks at who it is: there's only one. */
    private void rest(ServerLevel l) {
        HammerWorld w = HammerWorld.of(l.getServer());
        if (serial < 0) {
            serial = 0;
            if (mine < 0) { w.serial++; w.setDirty(); mine = w.serial; }
        }
        if (mine != w.serial) { discard(); return; }
        fall();
        if (getY() < l.getMinBuildHeight() - 20) { var s = l.getSharedSpawnPos(); setPos(s.getX() + 0.5, l.getMaxBuildHeight(), s.getZ() + 0.5); setDeltaMovement(Vec3.ZERO); }
        if (age % 20 == 1) w.lies(l.dimension(), blockPosition(), getItem());
        if (age % 30 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 5, 0.3, 0.4, 0.3, 0.15);
        // so you can find it
        if (age % 700 == 100 && l.canSeeSky(blockPosition().above())) Hammer.bolt(l, position());
    }

    private void fall() {
        boolean was = onGround();
        Vec3 v = getDeltaMovement();
        setDeltaMovement(was ? 0 : v.x * 0.9, Math.max(-2.5, v.y - 0.06), was ? 0 : v.z * 0.9);
        double fast = -v.y;
        move(MoverType.SELF, getDeltaMovement());
        baseTick();
        if (!was && onGround() && fast > 0.5 && level() instanceof ServerLevel l) {
            playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.6f);
            l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 24, 0.5, 0.1, 0.5, 0.1);
        }
    }

    /** To the hand that called it, through whatever is in the way. */
    private void fly(ServerLevel l, ServerPlayer p, boolean real) {
        Vec3 to = VR.aim(p, side).pos().subtract(position());
        double fast = Math.min(to.length(), Math.max(Hammer.quick(p) ? 3.6 : 2.2, to.length() / 12));
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 3, 0.15, 0.15, 0.15, 0.1);
        for (Entity e : Shock.near(p, position(), 1.6)) if (e instanceof LivingEntity && hit.add(e.getId())) { Shock.hurt(p, e, 9); Shock.shove(e, to.normalize().scale(0.5).add(0, 0.3, 0)); }
        if (to.length() < 2.6) {
            playSound(SoundEvents.TRIDENT_RETURN, 1f, 0.8f);
            Net.buzz(p, side.ordinal(), 0.3f, 1f);
            if (!real) { Hammer.back(p); discard(); }
            else if (Hammer.lift(p, getItem(), side)) discard();
            else { setOwner(null); mode(REST); }
            return;
        }
        Vec3 v = to.normalize().scale(fast);
        setDeltaMovement(v);
        setPos(position().add(v));
        hasImpulse = true;
        baseTick();
    }

    @Override protected boolean canHitEntity(Entity e) { return mode() == FLY && getOwner() != null && getOwner().level() == level() && e != getOwner() && !hit.contains(e.getId()) && super.canHitEntity(e); }

    @Override
    protected void onHitEntity(EntityHitResult h) {
        super.onHitEntity(h);
        if (!(getOwner() instanceof ServerPlayer p) || mode() != FLY || !hit.add(h.getEntity().getId())) return;
        Hammer.struck(p, h.getEntity(), 18);
        Shock.shove(h.getEntity(), getDeltaMovement().normalize().scale(1.1).add(0, 0.35, 0));
        Hammer.crash(p, h.getEntity().position()); // and on it goes
    }

    @Override
    protected void onHitBlock(BlockHitResult h) {
        super.onHitBlock(h);
        if (level().isClientSide || mode() != FLY || !(getOwner() instanceof ServerPlayer p)) return;
        setPos(h.getLocation().subtract(getDeltaMovement().normalize().scale(0.6)));
        if (p.level() == level()) Hammer.crash(p, h.getLocation());
        mode(WAIT);
        setDeltaMovement(0, 0.25, 0);
        hasImpulse = true;
    }
}
