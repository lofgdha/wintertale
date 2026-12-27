package dev.wintertale;

import java.util.stream.Collectors;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** The prize of the snowman fight. Snow falls around it, even indoors; a click turns the snow on and off. */
final class CrownBlock extends FloorDecorBlock implements EntityBlock {
    static final BooleanProperty SNOWING = BooleanProperty.create("snowing");
    private static final double RADIUS = 4;

    /** Holds nothing itself: the names carved on the item travel in the component map every block entity has. */
    static final class Memory extends BlockEntity {
        Memory(BlockPos pos, BlockState state) {
            super(WinterTale.CROWN_ENTITY.get(), pos, state);
        }
    }

    CrownBlock(Properties properties) {
        super(properties, 2, 15);
        registerDefaultState(defaultBlockState().setValue(SNOWING, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SNOWING);
    }

    @Override
    public int mood(BlockState state) {
        return 12;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Memory(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() && state.getValue(SNOWING) ? (world, pos, now, entity) -> snow(world, pos, world.getRandom()) : null;
    }

    private static void snow(Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            double x = pos.getX() + 0.5 + (random.nextDouble() * 2 - 1) * RADIUS;
            double y = pos.getY() + 1.5 + random.nextDouble() * 3;
            double z = pos.getZ() + 0.5 + (random.nextDouble() * 2 - 1) * RADIUS;
            if (level.getBlockState(BlockPos.containing(x, y, z)).isAir()) {
                level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0, -0.03, 0);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(SNOWING), Block.UPDATE_ALL);
            ItemLore lore = level.getBlockEntity(pos) instanceof Memory memory ? memory.components().get(DataComponents.LORE) : null;
            String carved = lore == null ? "" : lore.lines().stream().map(Component::getString).collect(Collectors.joining(" · "));
            Messages.overlay(player, Component.literal(carved.isEmpty() ? state.getValue(SNOWING) ? "Снег утих" : "Пошёл снег" : carved)
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }
}
