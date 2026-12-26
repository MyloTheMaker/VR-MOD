package dev.herovr.norse;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;

/** A piece of the rainbow road, a third of its width. Gone after a few seconds. */
public class RainbowBlock extends HalfTransparentBlock {
    public static final MapCodec<RainbowBlock> CODEC = simpleCodec(RainbowBlock::new);
    /** Whether the road runs east to west. */
    public static final BooleanProperty ALONG_X = BooleanProperty.create("along_x");
    /** From red to violet. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);

    public RainbowBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(ALONG_X, false).setValue(PART, 1));
    }

    @Override protected MapCodec<? extends HalfTransparentBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(ALONG_X, PART); }

    /** No seams, whichever pieces meet. */
    @Override protected boolean skipRendering(BlockState s, BlockState next, net.minecraft.core.Direction d) { return next.is(this) || super.skipRendering(s, next, d); }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos at, BlockState old, boolean moved) {
        super.onPlace(s, l, at, old, moved);
        if (!old.is(this)) l.scheduleTick(at, this, 90 + l.getRandom().nextInt(14));
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        l.removeBlock(at, false);
        int color = dev.herovr.ability.NorseAbilities.RAINBOW[s.getValue(PART) * 3];
        l.sendParticles(new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), 1.2f), at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0);
    }

    /** The red in the rainbow is fire: that's what keeps the giants out. */
    @Override
    public void stepOn(Level l, BlockPos at, BlockState s, Entity e) {
        if (!l.isClientSide && e instanceof Enemy && !e.fireImmune()) { e.igniteForSeconds(3); e.hurt(l.damageSources().hotFloor(), 2); }
        super.stepOn(l, at, s, e);
    }
}
