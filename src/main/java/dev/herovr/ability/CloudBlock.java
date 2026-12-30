package dev.herovr.ability;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the Cloud Pack puts under your feet: soft, and gone after eight seconds. */
public class CloudBlock extends HalfTransparentBlock {
    public static final MapCodec<CloudBlock> CODEC = simpleCodec(CloudBlock::new);
    public CloudBlock(Properties p) { super(p); }
    @Override protected MapCodec<? extends HalfTransparentBlock> codec() { return CODEC; }
    @Override public void fallOn(Level l, BlockState s, BlockPos at, Entity e, float far) {} // nobody ever got hurt by one

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos at, BlockState old, boolean moved) {
        super.onPlace(s, l, at, old, moved);
        l.scheduleTick(at, this, 160);
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        l.removeBlock(at, false);
        l.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.02);
    }
}
