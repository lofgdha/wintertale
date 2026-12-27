package dev.wintertale;

import java.util.ArrayDeque;
import java.util.HashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * String lights. Neighbours on the same wall join into one sagging curve: every block shows its own slice of it.
 * A click switches the whole string between steady, blinking and running light.
 */
final class GarlandBlock extends WallDecorBlock {
    private static final IntegerProperty MODE = IntegerProperty.create("mode", 0, 2);
    /** The longest single curve; longer strings are split into equal curves. Keep in step with SPAN in tools/gen.py. */
    private static final int SPAN = 7;
    /** Position i in a curve of n blocks is stored as n * (n - 1) / 2 + i. */
    private static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, SPAN * (SPAN + 1) / 2 - 1);
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final String[] MODE_NAMES = {"горит ровно", "мигает", "бегущий огонёк"};
    private static final int MAX_STRING = 256;

    GarlandBlock(Properties properties) {
        super(properties, 0, 3, 16, 15);
        registerDefaultState(defaultBlockState().setValue(MODE, 0).setValue(SHAPE, 0));
    }

    @Override
    public int mood(BlockState state) {
        return 2;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MODE, SHAPE);
    }

    /** Towards the right-hand end of the model, seen along its own axis. */
    private static Direction along(BlockState state) {
        return state.getValue(FACING).getClockWise();
    }

    private boolean joins(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state != null) {
            for (Direction side : new Direction[] {along(state), along(state).getOpposite()}) {
                BlockState other = context.getLevel().getBlockState(context.getClickedPos().relative(side));
                if (joins(state, other)) {
                    return state.setValue(MODE, other.getValue(MODE));
                }
            }
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (direction.getAxis() == along(state).getAxis()) {
            ticks.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    /** Lays the whole string out again after a neighbour came or went. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction along = along(state);
        BlockPos start = pos;
        int length = 1;
        while (length < MAX_STRING && joins(state, level.getBlockState(start.relative(along.getOpposite())))) {
            start = start.relative(along.getOpposite());
            length++;
        }
        BlockPos end = pos;
        while (length < MAX_STRING && joins(state, level.getBlockState(end.relative(along)))) {
            end = end.relative(along);
            length++;
        }
        int curves = (length + SPAN - 1) / SPAN;
        int done = 0;
        for (; curves > 0; curves--) {
            int size = (length - done + curves - 1) / curves;
            for (int i = 0; i < size; i++) {
                BlockPos at = start.relative(along, done + i);
                BlockState old = level.getBlockState(at);
                BlockState laid = old.setValue(SHAPE, size * (size - 1) / 2 + i);
                if (laid != old) {
                    level.setBlock(at, laid, QUIET);
                }
            }
            done += size;
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            int mode = (state.getValue(MODE) + 1) % 3;
            setMode(level, pos, mode);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 0.8F + mode * 0.2F);
            Messages.overlay(player, Component.literal("Гирлянда: " + MODE_NAMES[mode]));
        }
        return InteractionResult.SUCCESS;
    }

    private void setMode(Level level, BlockPos start, int mode) {
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            level.setBlock(pos, level.getBlockState(pos).setValue(MODE, mode), QUIET);
            for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                if (seen.size() < MAX_STRING && level.getBlockState(next).is(this) && seen.add(next.immutable())) {
                    queue.add(next.immutable());
                }
            }
        }
    }
}
