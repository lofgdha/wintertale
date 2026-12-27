package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A five block tall tree. Only the trunk column takes up blocks; the branches reach one block further out. */
final class BigTreeBlock extends Block implements Festive {
    private static final int PARTS = 5;
    private static final int MODES = 3;
    private static final int MAX_BALLS = 3;
    private static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);
    /** 0 is unlit, 1-3 are the colourful garland in its three modes, 4-6 the warm one. */
    private static final IntegerProperty LIGHTS = IntegerProperty.create("lights", 0, 2 * MODES);
    private static final IntegerProperty BALLS = IntegerProperty.create("balls", 0, MAX_BALLS);
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    BigTreeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(LIGHTS, 0).setValue(BALLS, 0));
    }

    static int light(BlockState state) {
        return state.getValue(LIGHTS) > 0 ? 13 : 0;
    }

    @Override
    public int mood(BlockState state) {
        return 2 + (state.getValue(LIGHTS) > 0 ? 2 : 0) + (state.getValue(BALLS) + 1) / 2;
    }

    @Override
    public int moodLimit() {
        return 30;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, LIGHTS, BALLS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int inset = Math.max(0, state.getValue(PART) * 2 - 3);
        return Block.box(inset, 0, inset, 16 - inset, 16, 16 - inset);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!canSurvive(defaultBlockState(), level, pos)) {
            return null;
        }
        for (int part = 1; part < PARTS; part++) {
            BlockPos above = pos.above(part);
            if (level.isOutsideBuildHeight(above) || !level.getBlockState(above).isAir()) {
                if (context.getPlayer() != null) {
                    Messages.overlay(context.getPlayer(), Component.literal("Для ёлки нужно " + PARTS + " свободных блоков в высоту"));
                }
                return null;
            }
        }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int part = 1; part < PARTS; part++) {
            level.setBlock(pos.above(part), state.setValue(PART, part), Block.UPDATE_ALL);
        }
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        int part = state.getValue(PART);
        return part == 0 ? below.isFaceSturdy(level, pos.below(), Direction.UP) : isPart(below, part - 1);
    }

    private boolean isPart(BlockState state, int part) {
        return state.is(this) && state.getValue(PART) == part;
    }

    /** The tree stands or falls as a whole; the loot table drops it from the lowest part only. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        int part = state.getValue(PART);
        boolean topGone = direction == Direction.UP && part < PARTS - 1 && !isPart(neighborState, part + 1);
        if (topGone || direction == Direction.DOWN && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem item) {
            if (item.getBlock() instanceof GarlandBlock garland) {
                int first = garland == WinterTale.GARLAND_WARM.get() ? MODES + 1 : 1;
                return decorate(state, state.setValue(LIGHTS, first), level, pos, player, "Гирлянда обвила ёлку");
            }
            if (item.getBlock() instanceof OrnamentBlock) {
                int balls = Math.min(MAX_BALLS, state.getValue(BALLS) + 1);
                return decorate(state, state.setValue(BALLS, balls), level, pos, player, "Игрушки: " + balls + " из " + MAX_BALLS);
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return decorate(state, state.setValue(LIGHTS, 0).setValue(BALLS, 0), level, pos, player, "Украшения сняты");
        }
        int lights = state.getValue(LIGHTS);
        if (lights == 0) {
            if (!level.isClientSide()) {
                Messages.overlay(player, Component.literal("Нажмите на ёлку гирляндой или ёлочным шаром. Украшения не тратятся"));
            }
            return InteractionResult.SUCCESS;
        }
        int mode = lights % MODES;
        int next = (lights - 1) / MODES * MODES + 1 + mode;
        return decorate(state, state.setValue(LIGHTS, next), level, pos, player, "Гирлянда: " + GarlandBlock.MODE_NAMES[mode]);
    }

    private InteractionResult decorate(BlockState old, BlockState wanted, Level level, BlockPos pos, Player player, String message) {
        if (!level.isClientSide()) {
            BlockPos base = pos.below(old.getValue(PART));
            for (int part = 0; part < PARTS; part++) {
                if (isPart(level.getBlockState(base.above(part)), part)) {
                    level.setBlock(base.above(part), wanted.setValue(PART, part), QUIET);
                }
            }
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.2F);
            Messages.overlay(player, Component.literal(message));
        }
        return InteractionResult.SUCCESS;
    }
}
