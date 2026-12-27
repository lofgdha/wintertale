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

/** A flat decoration on a wall. The outline is given for a block facing north. */
class WallDecorBlock extends AttachedBlock {
    protected static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int DEPTH = 4;

    private final int x0;
    private final int y0;
    private final int x1;
    private final int y1;

    WallDecorBlock(Properties properties, int x0, int y0, int x1, int y1) {
        super(properties.noCollision());
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    EnumProperty<Direction> facing() {
        return FACING;
    }

    @Override
    public int mood(BlockState state) {
        return 3;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(16 - x1, y0, 0, 16 - x0, y1, DEPTH);
            case EAST -> Block.box(0, y0, x0, DEPTH, y1, x1);
            case WEST -> Block.box(16 - DEPTH, y0, 16 - x1, 16, y1, 16 - x0);
            default -> Block.box(x0, y0, 16 - DEPTH, x1, y1, 16);
        };
    }
}
