package dev.wintertale;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import org.jspecify.annotations.Nullable;

/** Two minutes of snowballs: every hit on another player is a point. */
final class SnowFight {
    private static final int DURATION = 120 * 20;
    private static final int WARM_UP = 3 * 20;
    private static final int REFILL_EVERY = 10 * 20;
    private static final int REFILL_TO = 16;
    private static final int RADIUS = 48;
    /** Below 140, where freezing starts to hurt: only the frosty edges of the screen. */
    private static final int FROST = 130;

    private static final List<SnowFight> ACTIVE = new ArrayList<>();

    private final ServerLevel level;
    private final BlockPos center;
    private final Map<UUID, Integer> scores = new LinkedHashMap<>();
    private int age;

    private SnowFight(ServerLevel level, BlockPos center) {
        this.level = level;
        this.center = center.immutable();
    }

    /** Returns what went wrong, or null once the fight is on. */
    static @Nullable String start(ServerLevel level, BlockPos center) {
        for (SnowFight fight : ACTIVE) {
            if (fight.level == level && fight.center.closerThan(center, RADIUS * 2)) {
                return "Битва уже идёт!";
            }
        }
        if (SnowmanFight.isNear(level, center)) {
            return "Сначала разберитесь со снеговиками!";
        }
        SnowFight fight = new SnowFight(level, center);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.level() == level && !player.isSpectator() && player.blockPosition().closerThan(center, RADIUS)) {
                fight.scores.put(player.getUUID(), 0);
            }
        }
        if (fight.scores.size() < 2) {
            return "Для битвы нужны хотя бы двое игроков рядом";
        }
        ACTIVE.add(fight);
        fight.players().forEach(player -> Messages.chat(player, Component.literal(
                "Снежная битва! Две минуты, каждое попадание — очко. Снежки пополняются сами").withStyle(ChatFormatting.AQUA)));
        return null;
    }

    static boolean isNear(ServerLevel level, BlockPos pos) {
        return ACTIVE.stream().anyMatch(fight -> fight.level == level && fight.center.closerThan(pos, RADIUS * 2));
    }

    static void clear() {
        ACTIVE.clear();
    }

    static void tick() {
        ACTIVE.removeIf(SnowFight::advance);
    }

    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ItemSupplier thrown) || !thrown.getItem().is(Items.SNOWBALL)
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(event.getProjectile().getOwner() instanceof ServerPlayer thrower)) {
            return;
        }
        if (hit.getEntity() instanceof SnowmanEntity snowman) {
            SnowmanFight.onHit(thrower, snowman, event.getProjectile().getDeltaMovement());
            return;
        }
        if (!(hit.getEntity() instanceof ServerPlayer target) || thrower == target) {
            return;
        }
        for (SnowFight fight : ACTIVE) {
            if (fight.age >= WARM_UP && fight.scores.containsKey(thrower.getUUID()) && fight.scores.containsKey(target.getUUID())) {
                fight.score(thrower, target);
            }
        }
    }

    private void score(ServerPlayer thrower, ServerPlayer target) {
        scores.merge(thrower.getUUID(), 1, Integer::sum);
        target.setTicksFrozen(FROST);
        level.sendParticles(ParticleTypes.ITEM_SNOWBALL, target.getX(), target.getEyeY(), target.getZ(), 25, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, thrower.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.4F);
        showScore();
    }

    private List<ServerPlayer> players() {
        List<ServerPlayer> players = new ArrayList<>();
        for (UUID id : scores.keySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                players.add(player);
            }
        }
        return players;
    }

    /** Returns true when the fight is over. */
    private boolean advance() {
        List<ServerPlayer> players = players();
        if (players.size() < 2) {
            players.forEach(player -> Messages.chat(player, Component.literal("Битва прервана: соперник вышел")));
            return true;
        }
        if (age < WARM_UP) {
            if (age % 20 == 0) {
                players.forEach(player -> Messages.overlay(player, Component.literal("Начинаем через " + (WARM_UP - age) / 20)
                        .withStyle(ChatFormatting.GOLD)));
            }
        } else {
            if ((age - WARM_UP) % REFILL_EVERY == 0) {
                players.forEach(player -> Rewards.refillSnowballs(player, REFILL_TO));
            }
            if (age % 20 == 0) {
                showScore();
            }
        }
        if (++age <= WARM_UP + DURATION) {
            return false;
        }
        finish(players);
        return true;
    }

    private String table() {
        return players().stream().map(player -> player.getName().getString() + " " + scores.get(player.getUUID()))
                .collect(Collectors.joining("  :  "));
    }

    private void showScore() {
        int left = Math.max(0, (WARM_UP + DURATION - age) / 20);
        Component text = Component.literal(left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60 + "   " + table())
                .withStyle(ChatFormatting.AQUA);
        players().forEach(player -> Messages.overlay(player, text));
    }

    private void finish(List<ServerPlayer> players) {
        LogUtils.getLogger().info("Snow fight over: {}", table());
        int best = players.stream().mapToInt(player -> scores.get(player.getUUID())).max().orElse(0);
        List<ServerPlayer> winners = players.stream().filter(player -> scores.get(player.getUUID()) == best).toList();
        String result = winners.size() > 1 ? "Ничья! Какао всем"
                : "Победа: " + winners.getFirst().getName().getString();
        for (ServerPlayer player : players) {
            Messages.chat(player, Component.literal(result + "   (" + table() + ")").withStyle(ChatFormatting.GOLD));
        }
        for (ServerPlayer winner : winners) {
            Rewards.give(winner, new ItemStack(WinterTale.COCOA.get()));
            winner.level().sendParticles(ParticleTypes.FIREWORK, winner.getX(), winner.getY() + 2, winner.getZ(), 60, 0.3, 0.3, 0.3, 0.15);
        }
        level.playSound(null, center, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
