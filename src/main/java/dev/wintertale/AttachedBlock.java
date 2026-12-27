package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

/** Hangs on a neighbouring block and drops when that block goes. FACING points away from the support. */
abstract class AttachedBlock extends Block implements Festive {
    AttachedBlock(Properties properties) {
        super(properties);
    }

    abstract EnumProperty<Direction> facing();

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(facing());
        BlockPos support = pos.relative(facing.getOpposite());
        BlockState supportState = level.getBlockState(support);
        // Leaves have no sturdy faces, yet a tree is exactly where decorations belong.
        return supportState.is(BlockTags.LEAVES) || supportState.isFaceSturdy(level, support, facing);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = tryFace(context, context.getClickedFace());
        if (state != null) {
            return state;
        }
        for (Direction direction : context.getNearestLookingDirections()) {
            state = tryFace(context, direction.getOpposite());
            if (state != null) {
                return state;
            }
        }
        return null;
    }

    private @Nullable BlockState tryFace(BlockPlaceContext context, Direction face) {
        if (!facing().getPossibleValues().contains(face)) {
            return null;
        }
        BlockState state = defaultBlockState().setValue(facing(), face);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (direction == state.getValue(facing()).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }
}
