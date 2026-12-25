package dev.herovr.ability;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Ice from the Frost Gauntlet: gone after a few seconds, and the water it was made from is back. */
public class FrostBlock extends HalfTransparentBlock {
    public static final MapCodec<FrostBlock> CODEC = simpleCodec(FrostBlock::new);

    public FrostBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override protected MapCodec<? extends HalfTransparentBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(BlockStateProperties.WATERLOGGED); }
    @Override protected FluidState getFluidState(BlockState s) { return s.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s); }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos at, BlockState old, boolean moved) {
        super.onPlace(s, l, at, old, moved);
        l.scheduleTick(at, this, 80 + l.getRandom().nextInt(30));
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        l.removeBlock(at, false);
        l.sendParticles(ParticleTypes.SNOWFLAKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
    }
}
