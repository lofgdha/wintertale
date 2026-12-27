package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A glass ball: hangs from above, on any side, or simply lies on top. */
final class OrnamentBlock extends AttachedBlock {
    private static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    OrnamentBlock(Properties properties) {
        super(properties.noCollision());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    @Override
    EnumProperty<Direction> facing() {
        return FACING;
    }

    @Override
    public int mood(BlockState state) {
        return 1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case DOWN -> Block.box(4, 4, 4, 12, 16, 12);
            case UP -> Block.box(4, 0, 4, 12, 8, 12);
            case NORTH -> Block.box(4, 4, 8, 12, 14, 16);
            case SOUTH -> Block.box(4, 4, 0, 12, 14, 8);
            case WEST -> Block.box(8, 4, 4, 16, 14, 12);
            case EAST -> Block.box(0, 4, 4, 8, 14, 12);
        };
    }
}
