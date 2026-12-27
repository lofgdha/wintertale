package dev.wintertale;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The heart of the tree: a click shows the mood, a sneaking click starts the countdown once the mood is high enough. */
final class StarBlock extends FloorDecorBlock {
    static final int MOOD_NEEDED = 60;
    private static final int RADIUS = 10;
    private static final int PERIOD = 100;

    StarBlock(Properties properties) {
        super(properties, 2, 16);
    }

    @Override
    public int mood(BlockState state) {
        return 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            int mood = mood(level, pos);
            if (mood < MOOD_NEEDED) {
                Messages.overlay(player, Component.literal("Новогоднее настроение: " + mood + " из " + MOOD_NEEDED
                        + ". Добавьте разных украшений").withStyle(ChatFormatting.YELLOW));
            } else if (!player.isShiftKeyDown()) {
                Messages.overlay(player, Component.literal("Настроение: " + mood
                        + ". Присядьте и нажмите на звезду, чтобы начать отсчёт").withStyle(ChatFormatting.GREEN));
            } else if (!Celebration.start(serverLevel, pos)) {
                Messages.overlay(player, Component.literal("Праздник уже идёт!").withStyle(ChatFormatting.GOLD));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Sparks drifting off the rays. Runs on the client only. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + random.nextGaussian() * 0.35,
                    pos.getY() + 0.85 + random.nextGaussian() * 0.3, pos.getZ() + 0.5 + random.nextGaussian() * 0.35,
                    random.nextGaussian() * 0.008, 0.004, random.nextGaussian() * 0.008);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        level.scheduleTick(pos, this, PERIOD);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, PERIOD);
        NightGuest.consider(level, pos, random);
    }

    static int mood(Level level, BlockPos center) {
        Map<Block, Integer> kinds = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -RADIUS * 2, -RADIUS), center.offset(RADIUS, RADIUS, RADIUS))) {
            if (level.getBlockState(pos).getBlock() instanceof Festive festive) {
                BlockState found = level.getBlockState(pos);
                kinds.merge(found.getBlock(), festive.mood(found), Integer::sum);
            }
        }
        return kinds.entrySet().stream()
                .mapToInt(entry -> Math.min(entry.getValue(), ((Festive) entry.getKey()).moodLimit())).sum();
    }
}
