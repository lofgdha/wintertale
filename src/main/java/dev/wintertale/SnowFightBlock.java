package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A heap of snowballs with a flag. A click calls the snowmen, a sneaking click starts a fight between players. */
final class SnowFightBlock extends FloorDecorBlock {
    SnowFightBlock(Properties properties) {
        super(properties, 1, 13);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            String problem = player.isShiftKeyDown() ? SnowFight.start(serverLevel, pos) : SnowmanFight.start(serverLevel, pos, 1);
            if (problem != null) {
                Messages.overlay(player, Component.literal(problem));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
