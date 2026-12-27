package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** String lights. A click switches between steady, blinking and running light for the whole connected string. */
final class GarlandBlock extends WallDecorBlock {
    private static final IntegerProperty MODE = IntegerProperty.create("mode", 0, 2);
    private static final String[] MODE_NAMES = {"горит ровно", "мигает", "бегущий огонёк"};
    private static final int MAX_STRING = 256;

    GarlandBlock(Properties properties) {
        super(properties, 0, 6, 16, 14);
        registerDefaultState(defaultBlockState().setValue(MODE, 0));
    }

    @Override
    public int mood() {
        return 2;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MODE);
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
        var queue = new java.util.ArrayDeque<BlockPos>();
        var seen = new java.util.HashSet<BlockPos>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            level.setBlock(pos, level.getBlockState(pos).setValue(MODE, mode), Block.UPDATE_CLIENTS);
            for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                if (seen.size() < MAX_STRING && level.getBlockState(next).is(this) && seen.add(next.immutable())) {
                    queue.add(next.immutable());
                }
            }
        }
    }
}
