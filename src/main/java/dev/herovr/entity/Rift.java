package dev.herovr.entity;

import dev.herovr.ability.PowerServer;
import dev.herovr.ability.SetPowers;
import dev.herovr.gear.ModContent;
import dev.herovr.net.Net;
import dev.herovr.vr.VR;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One end of a pair of holes in space. What goes into one comes out of the other, just as fast. */
public class Rift extends Entity {
    public static final double RADIUS = 1.0;
    private static final int LASTS = 20 * 60 * 5;
    private static final EntityDataAccessor<Vector3f> FACING = SynchedEntityData.defineId(Rift.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(Rift.class, EntityDataSerializers.INT);

    /** Each player's two ends. */
    private static final Map<UUID, Rift[]> ALL = new HashMap<>();
    private static final Map<UUID, Integer> NEXT = new HashMap<>();

    private UUID owner;

    public Rift(EntityType<? extends Rift> type, Level level) { super(type, level); noPhysics = true; }

    /** Opens the end whose turn it is. center = the middle, facing = out of the wall. */
    public static Rift open(ServerPlayer p, Vec3 center, Vec3 facing, int color) {
        int n = NEXT.getOrDefault(p.getUUID(), 0);
        NEXT.put(p.getUUID(), 1 - n);
        Rift[] mine = ALL.computeIfAbsent(p.getUUID(), k -> new Rift[2]);
        if (mine[n] != null) mine[n].discard();
        Rift r = new Rift(ModContent.RIFT.get(), p.level());
        r.owner = p.getUUID();
        r.entityData.set(FACING, facing.toVector3f());
        r.entityData.set(COLOR, n == 0 ? color : turned(color));
        r.setPos(center.x, center.y - RADIUS, center.z);
        mine[n] = r;
        p.level().addFreshEntity(r);
        return r;
    }

    public static boolean close(UUID who) {
        Rift[] mine = ALL.remove(who);
        NEXT.remove(who);
        boolean any = false;
        if (mine != null) for (Rift r : mine) if (r != null && !r.isRemoved()) { r.discard(); any = true; }
        return any;
    }

    /** The second end is the opposite color. */
    private static int turned(int c) { return (c & 255) << 16 | (c >> 8 & 255) * 3 / 4 << 8 | c >> 16 & 255; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(FACING, new Vector3f(0, 0, 1)); b.define(COLOR, 0xFFFFFF); }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override public boolean isPickable() { return false; }

    public Vec3 facing() { return new Vec3(entityData.get(FACING)).normalize(); }
    public int color() { return entityData.get(COLOR); }
    public Vec3 center() { return position().add(0, RADIUS, 0); }

    private Rift other() {
        Rift[] mine = ALL.get(owner);
        if (mine == null || mine[0] != this && mine[1] != this) return null;
        Rift o = mine[0] == this ? mine[1] : mine[0];
        return o == null || o.isRemoved() || o.level() != level() ? null : o;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (tickCount > LASTS || owner == null || l.getServer().getPlayerList().getPlayer(owner) == null && tickCount > 100) { discard(); return; }
        Rift to = other();
        if (to == null) return;
        Vec3 n = facing(), c = center();
        for (Entity e : l.getEntities(this, new AABB(c, c).inflate(RADIUS + 0.4), e -> !(e instanceof Rift) && e.isAlive() && !e.isPassenger() && !e.isOnPortalCooldown())) {
            Vec3 rel = e.getBoundingBox().getCenter().subtract(c);
            double d = rel.dot(n), half = (Math.abs(n.x) + Math.abs(n.z)) * e.getBbWidth() / 2 + Math.abs(n.y) * e.getBbHeight() / 2;
            if (d > half + 0.12 || d < -half - 0.3 || rel.subtract(n.scale(d)).length() > RADIUS) continue;
            through(e, to);
        }
    }

    /** Sends something out of the other end. Returns false when there's no room there. */
    public boolean through(Entity e, Rift to) {
        Vec3 in = facing(), out = to.facing();
        double w = e.getBbWidth() / 2, h = e.getBbHeight();
        Vec3 at = null;
        for (double far = 0.15; far < 1.2 && at == null; far += 0.3) for (double up = 0; up <= 1 && at == null; up += 0.5) {
            Vec3 mid = to.center().add(out.scale((Math.abs(out.x) + Math.abs(out.z)) * w + Math.abs(out.y) * h / 2 + far)).add(0, up * (out.y < -0.5 ? -1 : 1), 0);
            Vec3 feet = mid.subtract(0, h / 2, 0);
            if (level().noCollision(e, e.getBoundingBox().move(feet.subtract(e.position())))) at = feet;
        }
        if (at == null) return false;
        Quaternionf turn = new Quaternionf().rotationTo(in.scale(-1).toVector3f(), out.toVector3f());
        Vec3 v = new Vec3(turn.transform((e instanceof ServerPlayer p ? SetPowers.velocity(p) : e.getDeltaMovement()).toVector3f()));
        if (v.dot(out) < 0.25) v = v.add(out.scale(0.25 - v.dot(out)));
        // walls to walls also turn you
        float yaw = Math.abs(in.y) > 0.7 || Math.abs(out.y) > 0.7 ? 0 : Mth.wrapDegrees(yaw(out) - yaw(in.scale(-1)));
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.3f);
        if (e instanceof ServerPlayer p) {
            PowerServer.cushion(p, 60);
            boolean vr = VR.isVR(p);
            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, vr ? p.getYRot() : p.getYRot() + yaw, p.getXRot());
            if (vr && yaw != 0) PacketDistributor.sendToPlayer(p, new Net.Turn(yaw));
            SetPowers.jumped(p);
            Net.buzz(p, 2, 0.2f, 0.7f);
        } else {
            e.teleportTo(at.x, at.y, at.z);
            e.setYRot(e.getYRot() + yaw);
            if (e instanceof LivingEntity l) l.setYHeadRot(l.getYHeadRot() + yaw);
        }
        e.setDeltaMovement(v);
        e.hurtMarked = true;
        e.fallDistance = 0;
        e.setPortalCooldown(12);
        to.level().playSound(null, to.getX(), to.getY(), to.getZ(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.5f);
        return true;
    }

    private static float yaw(Vec3 v) { return (float) Math.toDegrees(Math.atan2(-v.x, v.z)); }
}
