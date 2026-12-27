package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Five mandarins in a bowl: an empty hand takes one, a mandarin in hand goes back in. */
final class MandarinBowlBlock extends FloorDecorBlock {
    private static final int FULL = 5;
    private static final IntegerProperty LEFT = IntegerProperty.create("left", 0, FULL);

    MandarinBowlBlock(Properties properties) {
        super(properties, 2, 8);
        registerDefaultState(stateDefinition.any().setValue(LEFT, FULL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEFT);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(WinterTale.MANDARIN.get()) || state.getValue(LEFT) == FULL) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide()) {
            stack.consume(1, player);
            change(state, level, pos, 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(LEFT) == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            change(state, level, pos, -1);
            Rewards.give(player, new ItemStack(WinterTale.MANDARIN.get()));
        }
        return InteractionResult.SUCCESS;
    }

    private static void change(BlockState state, Level level, BlockPos pos, int by) {
        level.setBlock(pos, state.setValue(LEFT, state.getValue(LEFT) + by), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1.0F);
    }
}
