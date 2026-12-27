package dev.wintertale;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Click with an item to wrap it, with renamed paper to add a note, with an empty hand to open.
 * The giver cannot open their own gift by accident: they have to sneak.
 */
final class GiftBlock extends FloorDecorBlock implements EntityBlock {
    GiftBlock(Properties properties) {
        super(properties, 1, 13);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GiftBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof GiftBlockEntity gift)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        boolean note = stack.is(Items.PAPER) && stack.has(DataComponents.CUSTOM_NAME);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (note && gift.isGiver(player)) {
            gift.setNote(stack.getHoverName().getString());
            stack.consume(1, player);
            Messages.overlay(player, Component.literal("Записка вложена").withStyle(ChatFormatting.GREEN));
        } else if (gift.isEmpty()) {
            gift.wrap(stack.copy(), player);
            stack.consume(stack.getCount(), player);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 0.8F);
            Messages.overlay(player, Component.literal("Подарок упакован. Записка: переименуйте бумагу на наковальне и вложите её"));
        } else {
            Messages.overlay(player, Component.literal("Внутри уже что-то есть. Откройте пустой рукой"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof GiftBlockEntity gift) {
            if (gift.isEmpty()) {
                Messages.overlay(player, Component.literal("Коробка пуста. Нажмите с предметом в руке, чтобы упаковать его"));
            } else if (gift.isGiver(player) && !player.isShiftKeyDown()) {
                Messages.overlay(player, Component.literal("Это подарок от вас. Присядьте, чтобы забрать обратно"));
            } else {
                open(serverLevel, pos, player, gift);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void open(ServerLevel level, BlockPos pos, Player player, GiftBlockEntity gift) {
        String note = gift.note();
        String giver = gift.giverName();
        ItemStack content = gift.take();
        level.removeBlock(pos, false);
        Block.popResource(level, pos, content);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.6;
        double z = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.HEART, x, y + 0.5, z, 5, 0.4, 0.3, 0.4, 0);
        level.sendParticles(ParticleTypes.FIREWORK, x, y, z, 40, 0.2, 0.2, 0.2, 0.12);
        level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7F, 1.5F);
        Messages.chat(player, Component.literal("Подарок от " + giver + "!").withStyle(ChatFormatting.GOLD));
        if (!note.isEmpty()) {
            Messages.chat(player, Component.literal("«" + note + "»").withStyle(ChatFormatting.ITALIC));
        }
    }
}
