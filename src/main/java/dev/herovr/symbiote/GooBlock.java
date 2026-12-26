package dev.herovr.symbiote;

import com.mojang.serialization.MapCodec;
import dev.herovr.ability.Infected;
import dev.herovr.ability.SymbioteAbilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A puddle of it. It holds on to your feet, unless you're one of its own: then it closes your wounds. */
public class GooBlock extends Block {
    public static final MapCodec<GooBlock> CODEC = simpleCodec(GooBlock::new);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 2, 16);

    public GooBlock(Properties p) { super(p); }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }
    @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return Shapes.empty(); }
    @Override protected boolean canSurvive(BlockState s, LevelReader l, BlockPos at) { return l.getBlockState(at.below()).isFaceSturdy(l, at.below(), Direction.UP); }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos at, BlockPos from) {
        return d == Direction.DOWN && !s.canSurvive(l, at) ? Blocks.AIR.defaultBlockState() : s;
    }

    @Override
    protected void entityInside(BlockState s, Level l, BlockPos at, Entity e) {
        if (!(e instanceof LivingEntity) || Infected.of(e) != null) return;
        if (e instanceof net.minecraft.world.entity.player.Player p && SymbioteAbilities.oneOfThem(p)) {
            if (p instanceof ServerPlayer && p.tickCount % 20 == 0) p.heal(1);
            return;
        }
        e.makeStuckInBlock(s, new Vec3(0.55, 0.8, 0.55));
    }
}
