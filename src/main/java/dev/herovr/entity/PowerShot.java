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
    /** DISC flies on through three creatures, STAR follows one, FALLING bursts where it lands, MISSILE goes for its target and explodes, ORB and BLADE just hit, BOMB sticks and goes off later, SPELL does what it was told where it lands. */
    public enum Kind { DISC, STAR, FALLING, MISSILE, ORB, BLADE, BOMB, SPELL, BONE }

    private Kind kind = Kind.STAR;
    /** Thrown by something upgraded? */
    private final dev.herovr.gear.Upgrades.Boost upgraded = dev.herovr.gear.Upgrades.boost();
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

    private java.util.function.Consumer<Vec3> landed = at -> {};

    public static PowerShot spell(ServerPlayer p, ItemStack look, Vec3 from, Vec3 dir, float speed, java.util.function.Consumer<Vec3> landed) {
        PowerShot s = new PowerShot(ModContent.POWER_SHOT.get(), p.level());
        s.kind = Kind.SPELL;
        s.landed = landed;
        s.setOwner(p);
        s.setItem(look);
        s.setPos(from);
        s.shoot(dir.x, dir.y, dir.z, speed, 0);
        p.level().addFreshEntity(s);
        return s;
    }

    private LivingEntity target;
    private Vec3 goal;
    private boolean low;

    /** target may be null: then it goes to that place. */
    public static void missile(ServerPlayer p, Vec3 from, Vec3 dir, LivingEntity target, Vec3 goal) {
        // under a ceiling they go straight for it instead of up first
        var up = p.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(dir.scale(7)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        boolean low = up.getType() != HitResult.Type.MISS;
        if (low) dir = (target != null ? target.getBoundingBox().getCenter() : goal).subtract(from).normalize();
        PowerShot s = new PowerShot(ModContent.POWER_SHOT.get(), p.level());
        s.kind = Kind.MISSILE;
        s.low = low;
        s.target = target;
        s.goal = goal;
        s.setOwner(p);
        s.setItem(ModContent.MISSILE.toStack());
        s.setPos(from);
        s.shoot(dir.x, dir.y, dir.z, 0.7f, 0);
        p.level().addFreshEntity(s);
    }

    @Override protected Item getDefaultItem() { return Items.NETHER_STAR; }
    @Override protected double getDefaultGravity() { return kind == Kind.BOMB && stuck == 0 ? 0.03 : 0; }

    /** A bomb: ticks since it stuck, and to whom. */
    private int stuck;
    private Entity on;

    private void ticking(ServerLevel l) {
        if (on != null && on.isAlive()) setPos(on.getX(), on.getY() + on.getBbHeight() * 0.6, on.getZ());
        int every = stuck < 18 ? 6 : 3;
        if (stuck % every == 0) {
            playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 1.2f + stuck * 0.02f);
            l.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, 0.15f, 0.1f), 1.4f), getX(), getY() + 0.25, getZ(), 4, 0.05, 0.05, 0.05, 0);
        }
        if (++stuck < 34) return;
        if (getOwner() instanceof ServerPlayer p) {
            for (Entity e : Shock.near(p, position(), 3.6)) if (e instanceof LivingEntity) {
                Shock.hurt(p, e, 12);
                Shock.shove(e, e.getBoundingBox().getCenter().subtract(position()).normalize().scale(1).add(0, 0.45, 0));
            }
            dev.herovr.net.Net.show(this, new dev.herovr.net.Net.Show(dev.herovr.net.Net.Show.RING, p.getId(), position(), new Vec3(0, 1, 0), 0xFFB040, 4.5f));
        }
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.1f);
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && e != getOwner() && !hit.contains(e.getId()) && !(getOwner() instanceof Player p && e instanceof Player o && !p.canHarmPlayer(o));
    }

    @Override public void tick() {
        if (level().isClientSide) move(); else dev.herovr.gear.Upgrades.run(upgraded, this::move);
    }

    private void move() {
        if (stuck > 0 && level() instanceof ServerLevel l) { ticking(l); return; }
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (kind == Kind.BOMB) { if (tickCount > 100) discard(); return; }
        if (tickCount > (kind == Kind.MISSILE ? 120 : 60)) { if (kind == Kind.MISSILE) end(); else discard(); return; }
        if (kind == Kind.MISSILE) {
            l.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 2, 0.03, 0.03, 0.03, 0);
            l.sendParticles(ParticleTypes.SMALL_FLAME, getX(), getY() + 0.1, getZ(), 1, 0.02, 0.02, 0.02, 0);
            home();
            return;
        }
        l.sendParticles(kind == Kind.DISC || kind == Kind.BLADE || kind == Kind.BONE ? ParticleTypes.CRIT : ParticleTypes.END_ROD, getX(), getY() + 0.1, getZ(), 1, 0.02, 0.02, 0.02, 0);
        if (kind == Kind.STAR && tickCount > 1 && getOwner() instanceof ServerPlayer p) follow(p);
    }

    private void home() {
        if (tickCount < 7 && !low) return;
        Vec3 to = target != null && target.isAlive() ? target.getBoundingBox().getCenter() : goal;
        if (to == null) return;
        goal = to; // if it dies on the way, go on to where it was
        double speed = Math.min(1.5, 0.7 + tickCount * 0.03), left = to.distanceTo(position());
        if (left < 1) { end(); return; }
        setDeltaMovement(getDeltaMovement().normalize().lerp(to.subtract(position()).normalize(), Math.min(0.9, 0.12 + tickCount * 0.012)).normalize().scale(Math.min(speed, left)));
        hasImpulse = true;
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
        if (!(getOwner() instanceof ServerPlayer p) || kind == Kind.FALLING || kind == Kind.MISSILE || kind == Kind.SPELL) return;
        if (kind == Kind.BOMB) { on = h.getEntity(); return; }
        hit.add(h.getEntity().getId());
        Shock.hurt(p, h.getEntity(), kind == Kind.BONE ? 18 : kind == Kind.ORB ? 2.5f : kind == Kind.BLADE ? 4 : 6);
        if (kind == Kind.BONE) Shock.shove(h.getEntity(), getDeltaMovement().normalize().scale(0.9).add(0, 0.25, 0));
        if (kind == Kind.DISC && hit.size() < 3) return;
        end();
    }

    @Override
    protected void onHit(HitResult h) {
        super.onHit(h);
        if (level().isClientSide || isRemoved()) return;
        if (kind == Kind.SPELL) {
            discard();
            landed.accept(h.getLocation());
            return;
        }
        if (kind == Kind.BOMB) {
            stuck = 1;
            setPos(h.getLocation());
            setDeltaMovement(Vec3.ZERO);
            setNoGravity(true);
            hurtMarked = true;
            playSound(SoundEvents.SLIME_BLOCK_PLACE, 1f, 1.3f);
            return;
        }
        if (h.getType() == HitResult.Type.BLOCK || kind == Kind.FALLING || kind == Kind.MISSILE) end();
    }

    private void end() {
        if (kind == Kind.MISSILE) {
            if (getOwner() instanceof ServerPlayer p) for (Entity e : Shock.near(p, position(), 2.2)) if (e instanceof LivingEntity) {
                Shock.hurt(p, e, 5);
                Shock.shove(e, e.getBoundingBox().getCenter().subtract(position()).normalize().scale(0.5).add(0, 0.2, 0));
            }
            ((ServerLevel) level()).sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            ((ServerLevel) level()).sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 12, 0.2, 0.2, 0.2, 0.08);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.4f);
            discard();
            return;
        }
        if (kind == Kind.FALLING && getOwner() instanceof ServerPlayer p) for (Entity e : Shock.near(p, position(), 1.8)) if (e instanceof LivingEntity) Shock.hurt(p, e, 5);
        ((ServerLevel) level()).sendParticles(kind == Kind.DISC || kind == Kind.BLADE || kind == Kind.BONE ? ParticleTypes.CRIT : ParticleTypes.END_ROD, getX(), getY(), getZ(), kind == Kind.FALLING ? 16 : 8, 0.1, 0.1, 0.1, 0.12);
        playSound(kind == Kind.BONE ? SoundEvents.BONE_BLOCK_BREAK : kind == Kind.DISC || kind == Kind.BLADE ? SoundEvents.SHIELD_BLOCK : SoundEvents.AMETHYST_BLOCK_BREAK, kind == Kind.BONE ? 1.4f : 0.6f, kind == Kind.BONE ? 0.8f : kind == Kind.DISC ? 2f : 1.4f);
        discard();
    }
}
