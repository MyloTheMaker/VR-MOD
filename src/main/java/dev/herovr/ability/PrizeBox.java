package dev.herovr.ability;

import com.mojang.serialization.MapCodec;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Hangs in the air for half a minute. Heads, fists and clicks get something out of it, three times. Anybody's. */
public class PrizeBox extends Block {
    public static final MapCodec<PrizeBox> CODEC = simpleCodec(PrizeBox::new);
    public static final IntegerProperty LEFT = IntegerProperty.create("left", 1, 3);
    /** How long it still stays, in steps of five seconds. */
    public static final IntegerProperty TIME = IntegerProperty.create("time", 0, 5);

    public PrizeBox(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(LEFT, 3).setValue(TIME, 5)); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LEFT, TIME); }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos at, BlockState old, boolean moved) {
        super.onPlace(s, l, at, old, moved);
        if (!old.is(this)) l.scheduleTick(at, this, 100);
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        int t = s.getValue(TIME);
        if (t > 0) { l.setBlock(at, s.setValue(TIME, t - 1), 2); l.scheduleTick(at, this, 100); return; }
        l.removeBlock(at, false);
        l.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
    }

    /** Every tick for every player: is their head or a real hand of theirs bumping into one? */
    public static void bump(ServerPlayer p) {
        if (p.isSpectator()) return;
        if (!p.onGround()) {
            var b = p.getBoundingBox();
            for (double x : new double[]{p.getX(), b.minX + 0.05, b.maxX - 0.05}) for (double z : new double[]{p.getZ(), b.minZ + 0.05, b.maxZ - 0.05}) {
                // you touch it for a moment only, and the server may just see the one before or after
                BlockPos at = BlockPos.containing(x, b.maxY + 0.4, z);
                if (at.getY() > b.maxY - 0.12 && hit(p, at)) return;
            }
        }
        if (VR.isVR(p)) for (Side side : Side.values()) {
            Aim a = VR.hand(p, side);
            if (a == null) continue;
            for (Vec3 at : new Vec3[]{a.pos(), a.pos().add(0, 0.15, 0), a.pos().add(a.dir().scale(0.15))}) if (hit(p, BlockPos.containing(at))) { Net.buzz(p, side.ordinal(), 0.15f, 1f); return; }
        }
    }

    private static boolean hit(ServerPlayer p, BlockPos at) {
        BlockState s = p.level().getBlockState(at);
        if (!(s.getBlock() instanceof PrizeBox)) return false;
        open(s, p.serverLevel(), at, p);
        return true;
    }

    private static void open(BlockState s, ServerLevel l, BlockPos at, ServerPlayer p) {
        if (!PowerServer.ready(p, dev.herovr.HeroVR.id("box"), 11)) return;
        int left = s.getValue(LEFT) - 1;
        if (left > 0) l.setBlock(at, s.setValue(LEFT, left), 2); else l.removeBlock(at, false);
        Vec3 c = at.getCenter();
        Fx.puff(p, ParticleTypes.FIREWORK, c.add(0, 0.6, 0), 10, 0.2, 0.08);
        Fx.sound(p, c, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1f, 1.4f);
        if (left == 0) Fx.sound(p, c, SoundEvents.ITEM_FRAME_BREAK, 1f, 0.9f);
        Vec3 out = c.add(0, left == 0 ? 0.2 : 0.75, 0);
        int what = p.getRandom().nextInt(100);
        if (what < 55) LeaperAbilities.coins(p, out, 4 + p.getRandom().nextInt(4));
        else if (what < 70) give(p, SoundEvents.PLAYER_LEVELUP, new MobEffectInstance(MobEffects.REGENERATION, 160, 1), new MobEffectInstance(MobEffects.ABSORPTION, 900, 1));
        else if (what < 84) give(p, SoundEvents.BREEZE_JUMP, new MobEffectInstance(MobEffects.JUMP, 400, 2), new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400, 1));
        else if (what < 95) give(p, SoundEvents.BEACON_ACTIVATE, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 3), new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, 1), new MobEffectInstance(MobEffects.GLOWING, 160, 0));
        else { // well
            var e = EntityType.CHICKEN.create(l);
            if (e != null) { e.moveTo(out.x, out.y, out.z, p.getYRot(), 0); e.setDeltaMovement(0, 0.4, 0); l.addFreshEntity(e); }
        }
    }

    private static void give(ServerPlayer p, net.minecraft.sounds.SoundEvent s, MobEffectInstance... all) {
        for (var e : all) p.addEffect(e);
        Fx.sound(p, s, 0.8f, 1.4f);
        Fx.puff(p, ParticleTypes.HAPPY_VILLAGER, p.position().add(0, 1, 0), 14, 0.4, 0);
    }

    @Override protected void attack(BlockState s, Level l, BlockPos at, Player p) { if (p instanceof ServerPlayer sp) open(s, sp.serverLevel(), at, sp); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos at, Player p, BlockHitResult h) {
        if (p instanceof ServerPlayer sp) open(s, sp.serverLevel(), at, sp);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
