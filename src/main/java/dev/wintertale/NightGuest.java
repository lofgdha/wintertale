package dev.wintertale;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;

/** Once a night Ded Moroz drops by a decorated tree and leaves a gift for everyone nearby. */
final class NightGuest {
    static final int MOOD_NEEDED = 30;
    private static final int DARK = 5;
    private static final int REST = 12000;
    private static final int STAY = 200;
    private static final int NEARBY = 32;
    private static final int MAX_GIFTS = 4;
    private static final int REACH = 3;
    private static final int MAX_TREE = 24;

    private NightGuest() {}

    /** Called by a star now and then. */
    static void consider(ServerLevel level, BlockPos star, RandomSource random) {
        if (level.getSkyDarken() < DARK || random.nextInt(4) != 0) {
            return;
        }
        long now = level.getGameTime();
        long last = level.getData(WinterTale.LAST_VISIT.get());
        if (last != 0 && now - last < REST) {
            return;
        }
        if (StarBlock.mood(level, star) >= MOOD_NEEDED && visit(level, star)) {
            level.setData(WinterTale.LAST_VISIT.get(), now);
        }
    }

    /** Returns false if nobody is around or there is no free floor by the tree. */
    static boolean visit(ServerLevel level, BlockPos star) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.level() == level && player.blockPosition().closerThan(star, NEARBY)) {
                players.add(player);
            }
        }
        RandomSource random = level.getRandom();
        List<BlockPos> floor = freeFloor(level, star);
        if (players.isEmpty() || floor.size() < 2) {
            return false;
        }
        BlockPos guest = floor.remove(random.nextInt(floor.size()));
        Direction facing = Direction.getApproximateNearest(players.getFirst().getX() - guest.getX(), 0,
                players.getFirst().getZ() - guest.getZ());
        level.setBlock(guest, WinterTale.DED_MOROZ.get().defaultBlockState().setValue(FigureBlock.FACING,
                facing.getAxis().isHorizontal() ? facing : Direction.SOUTH), Block.UPDATE_ALL);
        level.scheduleTick(guest, WinterTale.DED_MOROZ.get(), STAY);
        level.sendParticles(ParticleTypes.SNOWFLAKE, guest.getX() + 0.5, guest.getY() + 1.0, guest.getZ() + 0.5, 80, 0.4, 0.8, 0.4, 0.05);
        level.playSound(null, guest, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0F, 1.6F);
        int gifts = Math.min(MAX_GIFTS, Math.min(players.size() + 1, floor.size()));
        for (int i = 0; i < gifts; i++) {
            BlockPos pos = floor.remove(random.nextInt(floor.size()));
            level.setBlock(pos, WinterTale.GIFTS.get(random.nextInt(WinterTale.GIFTS.size())).get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof GiftBlockEntity gift) {
                gift.wrap(Rewards.night(random), "", "Деда Мороза");
            }
        }
        for (ServerPlayer player : players) {
            Messages.chat(player, Component.literal("У ёлки звенит колокольчик: заглянул Дед Мороз!").withStyle(ChatFormatting.AQUA));
        }
        return true;
    }

    /** Free spots around the tree: in every column, the first floor met going down from the star. */
    private static List<BlockPos> freeFloor(ServerLevel level, BlockPos star) {
        Map<Integer, List<BlockPos>> byHeight = new HashMap<>();
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                BlockPos pos = star.offset(x, 0, z);
                if (Math.max(Math.abs(x), Math.abs(z)) < 2) {
                    continue;
                }
                for (int i = 0; i < MAX_TREE && level.getBlockState(pos).isAir(); i++) {
                    BlockPos below = pos.below();
                    if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                        if (level.getBlockState(pos.above()).isAir()) {
                            byHeight.computeIfAbsent(pos.getY(), y -> new ArrayList<>()).add(pos);
                        }
                        break;
                    }
                    pos = below;
                }
            }
        }
        // The floor is the most common height; tables and shelves are not.
        return byHeight.values().stream().max(Comparator.comparingInt(List::size)).orElseGet(ArrayList::new);
    }
}
