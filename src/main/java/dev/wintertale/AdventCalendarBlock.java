package dev.wintertale;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Twelve windows, one per game day for every player; sleeping brings the next one closer. The last window also holds
 * the photo painting, a single one for the whole world. Progress belongs to the player, not to the block, so breaking
 * the calendar or hanging a second one gives nothing extra. The block shows whoever got furthest.
 */
final class AdventCalendarBlock extends WallDecorBlock {
    private static final int WINDOWS = 12;
    private static final long DAY = 24000;
    private static final IntegerProperty OPENED = IntegerProperty.create("opened", 0, WINDOWS);

    AdventCalendarBlock(Properties properties) {
        super(properties, 0, 1, 16, 16);
        registerDefaultState(defaultBlockState().setValue(OPENED, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPENED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // The surprise is prepared in secret: a sneaking click hides a photo behind the last window.
        if (player.isShiftKeyDown()) {
            if (level.isClientSide()) {
                PhotoBlock.menu.accept(pos, true);
            }
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        int opened = player.getData(WinterTale.WINDOWS_OPENED.get());
        ServerLevel overworld = serverLevel.getServer().overworld();
        long today = Math.floorDiv(overworld.getOverworldClockTime(), DAY);
        if (opened >= WINDOWS) {
            Messages.overlay(player, Component.literal("Все окошки уже открыты. С наступающим!").withStyle(ChatFormatting.GOLD));
        } else if (opened > 0 && player.getData(WinterTale.WINDOW_DAY.get()) == today) {
            Messages.overlay(player, Component.literal("Сегодняшнее окошко уже открыто. Следующее ждёт утром").withStyle(ChatFormatting.YELLOW));
        } else {
            ItemStack reward = Rewards.window(opened);
            Messages.chat(player, Component.literal("Окошко " + (opened + 1) + " из " + WINDOWS + ": ")
                    .withStyle(ChatFormatting.GOLD).append(reward.getHoverName()));
            Rewards.give(player, reward);
            player.setData(WinterTale.WINDOWS_OPENED.get(), opened + 1);
            player.setData(WinterTale.WINDOW_DAY.get(), today);
            if (opened + 1 == WINDOWS && !overworld.getData(WinterTale.PHOTO_GIVEN.get())) {
                overworld.setData(WinterTale.PHOTO_GIVEN.get(), true);
                ItemStack painting = new ItemStack(WinterTale.PHOTO_PAINTING.get());
                String photo = overworld.getData(WinterTale.PHOTO_READY.get());
                if (!photo.isEmpty()) {
                    painting.set(WinterTale.PHOTO.get(), photo);
                }
                Block.popResourceFromFace(level, pos, state.getValue(FACING), painting);
                for (ServerPlayer friend : serverLevel.getServer().getPlayerList().getPlayers()) {
                    Messages.chat(friend, Component.literal("Из последнего окошка выпала картина. Она одна на всех, повесьте её вместе! Клик по картине меняет фото")
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
            if (opened + 1 > state.getValue(OPENED)) {
                level.setBlock(pos, state.setValue(OPENED, opened + 1), Block.UPDATE_ALL);
            }
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.3F);
            serverLevel.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
        }
        return InteractionResult.SUCCESS;
    }
}
