package dev.herovr.ability;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the Construct Gauntlet builds with. Gone after ten seconds or so. */
public class HardLight extends HalfTransparentBlock {
    public static final MapCodec<HardLight> CODEC = simpleCodec(HardLight::new);
    public HardLight(Properties p) { super(p); }
    @Override protected MapCodec<? extends HalfTransparentBlock> codec() { return CODEC; }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos at, BlockState old, boolean moved) {
        super.onPlace(s, l, at, old, moved);
        l.scheduleTick(at, this, 200 + l.getRandom().nextInt(20));
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        l.removeBlock(at, false);
        l.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
    }
}
