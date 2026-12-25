package dev.herovr.entity;

import dev.herovr.ability.Shock;
import dev.herovr.gear.ModContent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Things powers throw. The item it carries is how it looks; the kind is what it does. */
public class PowerShot extends ThrowableItemProjectile {
    /** DISC flies on through three creatures, STAR follows one, FALLING bursts where it lands. */
    public enum Kind { DISC, STAR, FALLING }

    private Kind kind = Kind.STAR;
    private final java.util.Set<Integer> hit = new java.util.HashSet<>();

    public PowerShot(EntityType<? extends PowerShot> type, Level level) { super(type, level); }

    public static void fire(ServerPlayer p, Kind kind, ItemStack look, Vec3 from, Vec3 dir, float speed) {
        PowerShot s = new PowerShot(ModContent.POWER_SHOT.get(), p.level());
        s.kind = kind;
        s.setOwner(p);
        s.setItem(look);
        s.setPos(from);
        s.shoot(dir.x, dir.y, dir.z, speed, 0);
        p.level().addFreshEntity(s);
    }

    @Override protected Item getDefaultItem() { return Items.NETHER_STAR; }
    @Override protected double getDefaultGravity() { return 0; }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && e != getOwner() && !hit.contains(e.getId()) && !(getOwner() instanceof Player p && e instanceof Player o && !p.canHarmPlayer(o));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (tickCount > 60) { discard(); return; }
        l.sendParticles(kind == Kind.DISC ? ParticleTypes.SMOKE : ParticleTypes.END_ROD, getX(), getY() + 0.1, getZ(), 1, 0.02, 0.02, 0.02, 0);
        if (kind == Kind.STAR && tickCount > 1 && getOwner() instanceof ServerPlayer p) follow(p);
    }

    private void follow(ServerPlayer p) {
        Vec3 v = getDeltaMovement(), way = v.normalize();
        LivingEntity best = null;
        double score = 0.4;
        for (Entity e : Shock.near(p, position(), 14)) {
            if (!(e instanceof LivingEntity t) || e instanceof net.minecraft.world.entity.animal.Animal) continue;
            double s = t.getBoundingBox().getCenter().subtract(position()).normalize().dot(way) - t.distanceTo(this) * 0.02;
            if (s > score && t.hasLineOfSight(this)) { score = s; best = t; }
        }
        if (best == null) return;
        Vec3 to = best.getBoundingBox().getCenter().subtract(position()).normalize();
        setDeltaMovement(way.lerp(to, 0.3).normalize().scale(v.length()));
        hasImpulse = true;
    }

    @Override
    protected void onHitEntity(EntityHitResult h) {
        super.onHitEntity(h);
        if (!(getOwner() instanceof ServerPlayer p) || kind == Kind.FALLING) return;
        hit.add(h.getEntity().getId());
        Shock.hurt(p, h.getEntity(), 6);
        if (kind == Kind.DISC && hit.size() < 3) return;
        end();
    }

    @Override
    protected void onHit(HitResult h) {
        super.onHit(h);
        if (level().isClientSide || isRemoved()) return;
        if (h.getType() == HitResult.Type.BLOCK || kind == Kind.FALLING) end();
    }

    private void end() {
        if (kind == Kind.FALLING && getOwner() instanceof ServerPlayer p) for (Entity e : Shock.near(p, position(), 1.8)) if (e instanceof LivingEntity) Shock.hurt(p, e, 5);
        ((ServerLevel) level()).sendParticles(kind == Kind.DISC ? ParticleTypes.CRIT : ParticleTypes.END_ROD, getX(), getY(), getZ(), kind == Kind.FALLING ? 16 : 8, 0.1, 0.1, 0.1, 0.12);
        playSound(kind == Kind.DISC ? SoundEvents.SHIELD_BLOCK : SoundEvents.AMETHYST_BLOCK_BREAK, 0.6f, kind == Kind.DISC ? 2f : 1.4f);
        discard();
    }
}
