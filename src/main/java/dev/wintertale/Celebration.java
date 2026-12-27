package dev.wintertale;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/** Ten seconds of countdown, twelve chimes, a minute of fireworks. */
final class Celebration {
    private static final int COUNTDOWN = 10 * 20;
    private static final int SHOW = 60 * 20;
    private static final int CHIMES = 12;
    private static final int AUDIENCE = 96;
    private static final int[] COLORS = {0xFF3B3B, 0xFFD23B, 0x3BD16F, 0x3B9BFF, 0xFF5FD0, 0xFFFFFF, 0xFF8A2B};

    private static final List<Celebration> ACTIVE = new ArrayList<>();
    /** The date for which the real midnight show has already been started. */
    private static LocalDate lastMidnight = LocalDate.MIN;

    private final ServerLevel level;
    private final BlockPos center;
    private int age;

    private Celebration(ServerLevel level, BlockPos center) {
        this.level = level;
        this.center = center.immutable();
    }

    static boolean start(ServerLevel level, BlockPos center) {
        for (Celebration other : ACTIVE) {
            if (other.level == level && other.center.closerThan(center, AUDIENCE)) {
                return false;
            }
        }
        ACTIVE.add(new Celebration(level, center));
        return true;
    }

    static void clear() {
        ACTIVE.clear();
        lastMidnight = LocalDate.MIN;
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 == 0) {
            checkClock(server);
        }
        ACTIVE.removeIf(Celebration::advance);
    }

    /** On 31 December the countdown starts by itself so that it ends at midnight by the server's clock. */
    private static void checkClock(MinecraftServer server) {
        LocalDateTime now = LocalDateTime.now();
        if (now.getMonthValue() != 12 || now.getDayOfMonth() != 31 || now.toLocalDate().equals(lastMidnight)) {
            return;
        }
        long left = ChronoUnit.MILLIS.between(now, now.toLocalDate().plusDays(1).atStartOfDay());
        if (left <= COUNTDOWN * 50L) {
            lastMidnight = now.toLocalDate();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level() instanceof ServerLevel level) {
                    start(level, player.blockPosition().above(3));
                }
            }
        }
    }

    /** Returns true when the show is over. */
    private boolean advance() {
        int left = COUNTDOWN - age;
        if (left > 0) {
            if (left % 20 == 0) {
                int seconds = left / 20;
                title(Component.literal(String.valueOf(seconds))
                        .withStyle(seconds <= 3 ? ChatFormatting.RED : ChatFormatting.GOLD), null, 22);
                level.playSound(null, center, SoundEvents.LEVER_CLICK, SoundSource.RECORDS, 4.0F, 1.6F);
            }
        } else {
            int show = -left;
            if (show == 0) {
                // From mid-December on, the year being welcomed is the next one.
                int year = LocalDate.now().plusDays(17).getYear();
                title(Component.literal("С Новым годом!").withStyle(ChatFormatting.GOLD),
                        Component.literal("Пусть " + year + " будет счастливым").withStyle(ChatFormatting.WHITE), 100);
            }
            if (show % 30 == 0 && show / 30 < CHIMES) {
                level.playSound(null, center, SoundEvents.BELL_BLOCK, SoundSource.RECORDS, 5.0F, 0.6F);
            }
            // Denser towards the end.
            if (show % (show > SHOW - 200 ? 3 : 10) == 0) {
                launch();
            }
        }
        return ++age > COUNTDOWN + SHOW;
    }

    private void title(Component text, Component subtitle, int stay) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.level() == level && player.blockPosition().closerThan(center, AUDIENCE)) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(0, stay, 10));
                player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle == null ? Component.empty() : subtitle));
                player.connection.send(new ClientboundSetTitleTextPacket(text));
            }
        }
    }

    private void launch() {
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 10 + random.nextDouble() * 14;
        int x = center.getX() + (int) Math.round(Math.cos(angle) * distance);
        int z = center.getZ() + (int) Math.round(Math.sin(angle) * distance);
        BlockPos pos = new BlockPos(x, center.getY(), z);
        if (!level.isLoaded(pos)) {
            return;
        }
        // Start above roofs and trees so that rockets never explode against a ceiling.
        for (int i = 0; i < 40 && !level.canSeeSky(pos); i++) {
            pos = pos.above();
        }
        FireworkExplosion.Shape[] shapes = FireworkExplosion.Shape.values();
        IntList colors = IntArrayList.of(COLORS[random.nextInt(COLORS.length)], COLORS[random.nextInt(COLORS.length)]);
        FireworkExplosion explosion = new FireworkExplosion(shapes[random.nextInt(shapes.length)], colors,
                IntList.of(0xFFF3C4), random.nextBoolean(), random.nextInt(3) == 0);
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + random.nextInt(2), List.of(explosion)));
        level.addFreshEntity(new FireworkRocketEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rocket));
    }
}
