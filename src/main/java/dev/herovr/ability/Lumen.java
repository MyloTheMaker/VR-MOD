package dev.herovr.ability;

import com.mojang.serialization.MapCodec;
import dev.herovr.gear.Loadout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Light in the air. Either a little ball that stays for five minutes (a tap breaks it), or only the shine of the ones that go round somebody. */
public class Lumen extends Block {
    public static final MapCodec<Lumen> CODEC = simpleCodec(Lumen::new);
    /** How often it goes on for another while; 0 is only a shine. */
    public static final IntegerProperty LEFT = IntegerProperty.create("left", 0, 3);
    private static final VoxelShape BALL = box(5, 5, 5, 11, 11, 11);

    public Lumen(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(LEFT, 0));
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LEFT); }
    @Override protected RenderShape getRenderShape(BlockState s) { return s.getValue(LEFT) > 0 ? RenderShape.MODEL : RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return s.getValue(LEFT) > 0 ? BALL : Shapes.empty(); }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos at) { return true; }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos at, BlockState old, boolean moved) {
        super.onPlace(s, l, at, old, moved);
        l.scheduleTick(at, this, s.getValue(LEFT) > 0 ? 2000 : 8);
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos at, RandomSource r) {
        int left = s.getValue(LEFT);
        if (left > 1) { l.setBlock(at, s.setValue(LEFT, left - 1), 2); return; }
        if (left > 0) {
            l.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.02);
        } else for (var p : l.players()) if (p.getEyePosition().distanceToSqr(at.getCenter()) < 3 && Loadout.of(p).isOn(Abilities.FOLLOW_LIGHTS)) { l.scheduleTick(at, this, 8); return; }
        l.removeBlock(at, false);
    }
}
