package dev.herovr.entity;

import dev.herovr.ability.Mechs;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.suit.MechItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * An empty suit of armor that flies in, lands facing the way you do and opens its back: walk (or click) into it.
 * It's only the picture of the suit; the item never leaves your suit slot. If there's no ground, it catches you.
 */
public class MechEntity extends Entity {
    public static final int ARRIVING = 0, WAITING = 1, LEAVING = 2;
    private static final int FLIGHT = 46, PATIENCE = 20 * 60;
    private static final EntityDataAccessor<ItemStack> STACK = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);

    private ServerPlayer owner;
    private UUID ownerId;
    private Vec3 from = Vec3.ZERO, goal = Vec3.ZERO;
    private boolean catching;
    private float facing;
    private int since;
    /** Client: how far open it is. */
    public float open, openLast;

    public MechEntity(EntityType<? extends MechEntity> type, Level level) { super(type, level); noPhysics = true; }

    private static MechEntity make(ServerPlayer p, ItemStack stack, Vec3 at) {
        MechEntity e = new MechEntity(ModContent.MECH_SUIT.get(), p.level());
        e.owner = p;
        e.ownerId = p.getUUID();
        e.entityData.set(STACK, stack.copy());
        e.facing = p.getYRot();
        e.setPos(at);
        e.setYRot(e.facing);
        e.yRotO = e.facing;
        return e;
    }

    public static MechEntity call(ServerPlayer p, ItemStack stack) {
        Vec3 spot = spot(p), ahead = Vec3.directionFromRotation(0, p.getYRot());
        double far = 0; // as far off as things move all the way from there: it would get stuck in a sleeping chunk
        while (far < 34 && p.serverLevel().isPositionEntityTicking(net.minecraft.core.BlockPos.containing((spot == null ? p.position() : spot).add(ahead.scale(far + 2))))) far += 2;
        MechEntity e = make(p, stack, (spot == null ? p.position() : spot).add(ahead.scale(far)).add(0, 26, 0));
        e.catching = spot == null;
        e.goal = spot == null ? p.position() : spot;
        e.from = e.position();
        e.setYRot(e.facing + 180);
        p.level().addFreshEntity(e);
        return e;
    }

    /** It steps off ahead of you, closes, and flies away where you can see it. */
    public static void stepOut(ServerPlayer p, ItemStack stack) {
        MechEntity e = make(p, stack, p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(1.4)));
        e.entityData.set(MODE, LEAVING);
        p.level().addFreshEntity(e);
    }

    /** On the ground in front of you, or null when there's none. */
    private static Vec3 spot(ServerPlayer p) {
        Vec3 d = Vec3.directionFromRotation(0, p.getYRot()), eye = p.getEyePosition();
        var wall = p.level().clip(new ClipContext(eye, eye.add(d.scale(3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 over = eye.add(d.scale(Math.max(0.3, wall.getLocation().distanceTo(eye) - 0.5)));
        var floor = p.level().clip(new ClipContext(over, over.add(0, -5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return floor.getType() == HitResult.Type.MISS || Math.abs(floor.getLocation().y - p.getY()) > 2.5 ? null : floor.getLocation();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(STACK, ItemStack.EMPTY); b.define(MODE, ARRIVING); }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override public boolean isPickable() { return mode() == WAITING; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }

    public ItemStack stack() { return entityData.get(STACK); }
    public int mode() { return entityData.get(MODE); }
    private void mode(int m) { entityData.set(MODE, m); since = 0; }

    private void sound(net.minecraft.sounds.SoundEvent s, float volume, float pitch) { level().playSound(null, getX(), getY(), getZ(), s, SoundSource.PLAYERS, volume, pitch); }

    public void leave() {
        if (mode() == LEAVING) return;
        mode(LEAVING);
        if (ownerId != null) Mechs.gone(ownerId, this);
    }

    private void enter() {
        ItemStack s = stack();
        discard();
        Mechs.up(owner, s);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) {
            openLast = open;
            open = Mth.clamp(open + (mode() == WAITING ? 0.1f : -0.15f), 0, 1);
            return;
        }
        since++;
        if (mode() == LEAVING) {
            int t = since - 10;
            if (t > 0) {
                if (t == 1) sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.7f);
                Vec3 d = Vec3.directionFromRotation(0, getYRot());
                setPos(position().add(d.scale(Math.min(1.4, t * t * 0.0016))).add(0, Math.min(1.5, 0.05 + t * 0.045), 0));
                jets(l);
            }
            if (since > 70) discard();
            return;
        }
        if (owner == null || owner.isRemoved() || !owner.isAlive() || owner.level() != l || !(Loadout.of(owner).own(GearSlot.SUIT).getItem() instanceof MechItem) || Loadout.of(owner).suited()) { leave(); return; }
        if (mode() == ARRIVING) arrive(l);
        else {
            Vec3 d = owner.position().subtract(position());
            if (since > 8 && d.horizontalDistance() < 0.95 && Math.abs(d.y) < 1.3) enter();
            else if (since > PATIENCE || d.length() > 48) leave();
        }
    }

    private void arrive(ServerLevel l) {
        double k = Math.min(1, since / (double) (catching ? 28 : FLIGHT));
        if (catching) goal = owner.position();
        Vec3 off = from.subtract(goal);
        Vec3 way = new Vec3(getX(), getY(), getZ());
        // sideways it slows down early, so it comes down the last bit upright
        double side = Math.pow(1 - k, 2.6), up = Math.pow(1 - k, 1.7);
        setPos(goal.x + off.x * side, goal.y + off.y * up, goal.z + off.z * side);
        float turn = (float) Mth.clamp((k - 0.6) / 0.3, 0, 1);
        setYRot(facing + 180 * (1 - turn * turn * (3 - 2 * turn)));
        jets(l);
        if (since % 6 == 1) sound(SoundEvents.FIRECHARGE_USE, 0.6f, 1.4f - (float) k * 0.6f);
        if (catching && way.distanceTo(owner.position()) < 1.2 && since > 10) { enter(); return; }
        if (k < 1) return;
        if (catching) { enter(); return; }
        setPos(goal);
        setYRot(facing);
        mode(WAITING);
        sound(SoundEvents.IRON_GOLEM_STEP, 1.5f, 0.6f);
        sound(SoundEvents.ANVIL_LAND, 0.35f, 0.6f);
        sound(SoundEvents.PISTON_EXTEND, 0.7f, 1.2f);
        l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 24, 0.4, 0.05, 0.4, 0.09);
    }

    private void jets(ServerLevel l) {
        l.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 1, 0.1, 0, 0.1, 0.01);
        l.sendParticles(ParticleTypes.SMALL_FLAME, getX(), getY(), getZ(), 2, 0.12, 0, 0.12, 0.02);
    }

    /** Reaching out and touching it works too. */
    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (mode() != WAITING) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (p != owner) return InteractionResult.PASS;
        enter();
        return InteractionResult.CONSUME;
    }

    @Override
    public void remove(RemovalReason why) {
        super.remove(why);
        if (ownerId != null && !level().isClientSide) Mechs.gone(ownerId, this);
    }
}
