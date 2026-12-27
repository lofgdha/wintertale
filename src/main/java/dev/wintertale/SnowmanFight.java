package dev.wintertale;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Players together against five waves of snowmen. Nobody loses real health, only warmth. */
final class SnowmanFight {
    private record Wave(String name, int plain, int quick, int big, boolean king) {}

    /** Numbers for two players. */
    private static final List<Wave> WAVES = List.of(
            new Wave("Разминка", 4, 0, 0, false),
            new Wave("Окружение", 6, 0, 0, false),
            new Wave("Быстрые", 2, 5, 0, false),
            new Wave("Крепыши", 2, 0, 3, false),
            new Wave("Снежный король", 2, 0, 0, true));
    static final int LAST_WAVE = WAVES.size();

    private static final List<Supplier<ItemStack>> TREATS = List.of(
            () -> new ItemStack(WinterTale.MANDARIN.get(), 3),
            () -> new ItemStack(WinterTale.GINGERBREAD.get(), 3),
            () -> new ItemStack(WinterTale.COCOA.get()),
            () -> new ItemStack(WinterTale.OLIVIER.get()));

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int RADIUS = 40;
    private static final int PAUSE = 10 * 20;
    private static final int WARMTH = 5;
    private static final int WARMTH_AFTER_THAW = 3;
    private static final int THAW_TIME = 3 * 20;
    private static final double THAW_REACH = 2.5;
    /** One wide throw must not take several hearts at once. */
    private static final int MERCY = 20;
    private static final int REFILL_EVERY = 8 * 20;
    private static final int REFILL_TO = 16;
    private static final int LOOT = 3;
    private static final int FROST = 130;
    private static final int GLOW_AFTER = 45 * 20;
    private static final int MAX_HELPERS = 3;
    private static final int SNOW_RADIUS = 20;
    private static final int SNOW_HEIGHT = 12;
    /** Columns covered per tick: the snow reaches the edge in about ten seconds. */
    private static final int SNOW_PER_TICK = 6;

    private static final Identifier FROZEN = Identifier.fromNamespaceAndPath(WinterTale.MODID, "frozen");
    private static final AttributeModifier STUCK = new AttributeModifier(FROZEN, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private static final List<SnowmanFight> ACTIVE = new ArrayList<>();

    private static final class Fighter {
        private int warmth = WARMTH;
        private boolean frozen;
        private int thaw;
        private int mercy;
        private int hits;
        private @Nullable SnowdriftEntity drift;
    }

    private final ServerLevel level;
    private final BlockPos center;
    private final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
    private final List<SnowmanEntity> snowmen = new ArrayList<>();
    private final Map<UUID, UUID> targets = new LinkedHashMap<>();
    private final ServerBossEvent bar;
    private @Nullable SnowmanEntity king;
    private int wave;
    private int pause = PAUSE / 2;
    private int waveAge;
    private int waveHits = 1;
    private int sinceSwing;
    private final List<BlockPos> bare;
    private int covered;
    private int age;

    private SnowmanFight(ServerLevel level, BlockPos center, int wave) {
        this.level = level;
        this.center = center.immutable();
        this.wave = wave;
        this.bare = columns(level.getRandom());
        this.bar = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()), Component.empty(),
                BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    }

    /** Returns what went wrong, or null once the fight is on. */
    static @Nullable String start(ServerLevel level, BlockPos center, int firstWave) {
        if (isNear(level, center) || SnowFight.isNear(level, center)) {
            return "Битва уже идёт!";
        }
        SnowmanFight fight = new SnowmanFight(level, center, firstWave - 1);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (fight.isPresent(player)) {
                fight.fighters.put(player.getUUID(), new Fighter());
            }
        }
        if (fight.fighters.isEmpty()) {
            return "Рядом нет игроков";
        }
        if (fight.findSpot(12, 16) == null) {
            return "Снеговикам негде встать: нужно открытое место вокруг";
        }
        ACTIVE.add(fight);
        fight.tell(Component.literal("Снеговики идут! Пять волн, в конце Снежный король. У каждого пять сердечек тепла").withStyle(ChatFormatting.AQUA));
        fight.tell(Component.literal(fight.fighters.size() > 1 ? "Замёрзшего можно спасти: постойте рядом три секунды"
                : "Вы одни, и разморозить вас некому: берегите тепло").withStyle(ChatFormatting.GRAY));
        fight.present().forEach(player -> Rewards.refillSnowballs(player, REFILL_TO));
        LOGGER.info("Snowman fight started with {} players", fight.fighters.size());
        return null;
    }

    static boolean isNear(ServerLevel level, BlockPos pos) {
        return ACTIVE.stream().anyMatch(fight -> fight.level == level && fight.center.closerThan(pos, RADIUS * 2));
    }

    /** Whether a fight still keeps the snow at this spot. */
    static boolean isSnowing(ServerLevel level, BlockPos pos) {
        return ACTIVE.stream().anyMatch(fight -> fight.level == level && fight.center.closerThan(pos, SNOW_RADIUS * 2));
    }

    static void clear() {
        ACTIVE.clear();
    }

    static void tick() {
        ACTIVE.removeIf(fight -> {
            boolean over = fight.advance();
            if (over) {
                fight.cleanUp();
            }
            return over;
        });
    }

    /** A player's snowball met a snowman. */
    static void onHit(ServerPlayer thrower, SnowmanEntity snowman, Vec3 motion) {
        for (SnowmanFight fight : ACTIVE) {
            Fighter fighter = fight.fighters.get(thrower.getUUID());
            if (fighter == null || fighter.frozen || !fight.snowmen.contains(snowman) || snowman.isMelting()) {
                continue;
            }
            fighter.hits++;
            boolean wasAngry = fight.isKingAngry();
            thrower.level().playSound(null, thrower.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.5F);
            if (snowman.takeHit(motion)) {
                Rewards.giveSnowballs(thrower, LOOT);
                if (snowman == fight.king) {
                    fight.snowmen.stream().filter(other -> other != snowman && !other.isMelting()).forEach(SnowmanEntity::melt);
                }
            } else if (!wasAngry && fight.isKingAngry()) {
                fight.tell(Component.literal("Король разозлился: начинается метель!").withStyle(ChatFormatting.BLUE));
                fight.level.playSound(null, snowman.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.8F);
            }
        }
    }

    static boolean isFrozen(ServerPlayer player) {
        return ACTIVE.stream().map(fight -> fight.fighters.get(player.getUUID())).anyMatch(fighter -> fighter != null && fighter.frozen);
    }

    // ---- what snowmen ask

    @Nullable ServerPlayer targetOf(SnowmanEntity snowman) {
        List<ServerPlayer> standing = standing();
        if (standing.isEmpty()) {
            return null;
        }
        UUID current = targets.get(snowman.getUUID());
        for (ServerPlayer player : standing) {
            if (player.getUUID().equals(current) && snowman.getRandom().nextInt(120) != 0) {
                return player;
            }
        }
        ServerPlayer chosen = standing.get(snowman.getRandom().nextInt(standing.size()));
        targets.put(snowman.getUUID(), chosen.getUUID());
        return chosen;
    }

    /** Only a few swing at once, and the throws are spread out in time. */
    boolean allowSwing() {
        int limit = Math.min(3, (wave >= 2 ? 1 : 0) + Math.min(2, fighters.size()));
        int gap = fighters.size() == 1 ? 28 : wave < 2 ? 20 : 15;
        if (sinceSwing < gap || snowmen.stream().filter(SnowmanEntity::isSwinging).count() >= limit) {
            return false;
        }
        sinceSwing = 0;
        return true;
    }

    boolean canBeHit(ServerPlayer player) {
        Fighter fighter = fighters.get(player.getUUID());
        return fighter != null && !fighter.frozen && isPresent(player);
    }

    boolean isKingAngry() {
        return king != null && !king.isRemoved() && king.hitsLeft() * 2 <= waveHits;
    }

    boolean wantsHelpers() {
        return snowmen.stream().filter(snowman -> snowman != king && !snowman.isMelting()).count() < MAX_HELPERS;
    }

    void callHelpers() {
        spawn(SnowmanKind.QUICK, 6, 12);
        if (fighters.size() > 1) {
            spawn(SnowmanKind.QUICK, 6, 12);
        }
    }

    void relocate(SnowmanEntity snowman) {
        BlockPos spot = findSpot(8, 14);
        if (spot != null) {
            snowman.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
    }

    void splash(Vec3 at, double reach) {
        for (ServerPlayer player : standing()) {
            if (player.position().distanceTo(at) < reach + 0.3) {
                hitPlayer(player);
            }
        }
    }

    void hitPlayer(ServerPlayer player) {
        Fighter fighter = fighters.get(player.getUUID());
        if (fighter == null || fighter.frozen || fighter.mercy > 0 || !ACTIVE.contains(this)) {
            return;
        }
        fighter.mercy = MERCY;
        fighter.warmth--;
        player.setTicksFrozen(FROST);
        level.sendParticles(ParticleTypes.ITEM_SNOWBALL, player.getX(), player.getEyeY(), player.getZ(), 25, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.8F, 1.0F);
        if (fighter.warmth <= 0) {
            freeze(player, fighter);
        }
        showWarmth();
    }

    // ---- freezing

    private void freeze(ServerPlayer player, Fighter fighter) {
        fighter.frozen = true;
        fighter.thaw = 0;
        player.stopRiding();
        stick(player, true);
        SnowdriftEntity drift = new SnowdriftEntity(WinterTale.SNOWDRIFT.get(), level);
        drift.setPos(player.position());
        level.addFreshEntity(drift);
        fighter.drift = drift;
        LOGGER.info("Snowman fight: {} is frozen", player.getName().getString());
        if (standing().isEmpty()) {
            return;
        }
        tell(Component.literal(player.getName().getString() + " в сугробе! Постойте рядом три секунды").withStyle(ChatFormatting.RED));
    }

    private void thaw(ServerPlayer player, Fighter fighter, int warmth) {
        fighter.frozen = false;
        fighter.warmth = warmth;
        fighter.mercy = MERCY * 2;
        dropDrift(fighter);
        stick(player, false);
        player.setTicksFrozen(0);
        level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.6, player.getZ(), 6, 0.4, 0.3, 0.4, 0);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.6F);
        LOGGER.info("Snowman fight: {} is free again", player.getName().getString());
    }

    private static void dropDrift(Fighter fighter) {
        if (fighter.drift != null) {
            fighter.drift.discard();
            fighter.drift = null;
        }
    }

    private static void stick(ServerPlayer player, boolean stuck) {
        for (Holder<Attribute> attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                if (stuck) {
                    instance.addOrUpdateTransientModifier(STUCK);
                } else {
                    instance.removeModifier(FROZEN);
                }
            }
        }
    }

    private void tickFighter(ServerPlayer player, Fighter fighter) {
        fighter.mercy = Math.max(0, fighter.mercy - 1);
        if (!fighter.frozen) {
            return;
        }
        player.setTicksFrozen(FROST);
        // A player who came back is a new entity without the modifier.
        stick(player, true);
        if (fighter.drift != null && fighter.drift.distanceToSqr(player) > 0.04) {
            fighter.drift.setPos(player.position());
        }
        boolean warmed = standing().stream().anyMatch(friend -> friend.distanceTo(player) < THAW_REACH);
        fighter.thaw = warmed ? fighter.thaw + 1 : Math.max(0, fighter.thaw - 1);
        if (warmed && fighter.thaw % 10 == 0) {
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.2, player.getZ(), 1, 0.3, 0.2, 0.3, 0);
        }
        if (fighter.thaw >= THAW_TIME) {
            thaw(player, fighter, WARMTH_AFTER_THAW);
        }
    }

    // ---- the course of the fight

    private boolean isPresent(ServerPlayer player) {
        return player.level() == level && player.isAlive() && !player.isSpectator() && player.blockPosition().closerThan(center, RADIUS);
    }

    private List<ServerPlayer> online() {
        List<ServerPlayer> players = new ArrayList<>();
        for (UUID id : fighters.keySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                players.add(player);
            }
        }
        return players;
    }

    private List<ServerPlayer> present() {
        return online().stream().filter(this::isPresent).toList();
    }

    private List<ServerPlayer> standing() {
        return present().stream().filter(player -> !fighters.get(player.getUUID()).frozen).toList();
    }

    private void tell(Component text) {
        online().forEach(player -> Messages.chat(player, text));
    }

    /** Returns true when the fight is over. */
    private boolean advance() {
        List<ServerPlayer> present = present();
        for (ServerPlayer player : present) {
            tickFighter(player, fighters.get(player.getUUID()));
        }
        if (standing().isEmpty()) {
            lose(present.isEmpty());
            return true;
        }
        sinceSwing++;
        snowfall(present);
        if (pause > 0) {
            if (pause % 20 == 0) {
                Component text = Component.literal("Волна " + (wave + 1) + " «" + WAVES.get(wave).name() + "» через " + pause / 20)
                        .withStyle(ChatFormatting.GOLD);
                present.forEach(player -> Messages.overlay(player, text));
            }
            if (--pause == 0) {
                startWave();
            }
        } else {
            snowmen.removeIf(SnowmanEntity::isRemoved);
            if (snowmen.isEmpty()) {
                if (wave + 1 == LAST_WAVE) {
                    win(present);
                    return true;
                }
                endWave(present);
            } else {
                runWave(present);
            }
        }
        updateBar(present);
        return false;
    }

    private void runWave(List<ServerPlayer> present) {
        waveAge++;
        present.forEach(Rewards::reload);
        if (waveAge % REFILL_EVERY == 0) {
            present.forEach(player -> Rewards.refillSnowballs(player, REFILL_TO));
        }
        if (waveAge % 20 == 0) {
            showWarmth();
        }
        // The last ones may hide behind a hill.
        if (waveAge == GLOW_AFTER) {
            snowmen.forEach(snowman -> snowman.setGlowingTag(!snowman.isMelting()));
        }
        for (SnowmanEntity snowman : snowmen) {
            if (!snowman.isMelting() && !snowman.blockPosition().closerThan(center, RADIUS)) {
                relocate(snowman);
            }
        }
    }

    /** Offsets around the heap from near to far, with a ragged edge. */
    private static List<BlockPos> columns(RandomSource random) {
        Map<BlockPos, Double> order = new HashMap<>();
        for (int x = -SNOW_RADIUS; x <= SNOW_RADIUS; x++) {
            for (int z = -SNOW_RADIUS; z <= SNOW_RADIUS; z++) {
                double distance = Math.sqrt(x * x + z * z) + random.nextDouble() * 3;
                if (distance <= SNOW_RADIUS) {
                    order.put(new BlockPos(x, 0, z), distance);
                }
            }
        }
        return order.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
    }

    /** Snow falls harder with every wave, and its cover spreads from the heap. Only open ground is covered, never rooms. */
    private void snowfall(List<ServerPlayer> present) {
        for (int i = 0; i < SNOW_PER_TICK && covered < bare.size(); i++) {
            BlockPos column = center.offset(bare.get(covered++));
            if (!level.isLoaded(column)) {
                continue;
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            BlockState snow = WinterTale.FIGHT_SNOW.get().defaultBlockState();
            if (Math.abs(top.getY() - center.getY()) <= SNOW_HEIGHT && level.getBlockState(top).isAir() && snow.canSurvive(level, top)) {
                level.setBlock(top, snow, Block.UPDATE_CLIENTS);
            }
        }
        if (age++ % 4 != 0) {
            return;
        }
        boolean storm = king != null && pause == 0;
        int flakes = storm ? isKingAngry() ? 110 : 80 : 30 + 10 * wave;
        for (ServerPlayer player : present) {
            if (level.canSeeSky(player.blockPosition().above())) {
                level.sendParticles(player, ParticleTypes.SNOWFLAKE, false, false, player.getX(), player.getY() + 5, player.getZ(),
                        flakes, 8, 2.5, 8, storm ? 0.12 : 0.02);
            }
        }
    }

    private void startWave() {
        Wave plan = WAVES.get(wave);
        waveAge = 0;
        targets.clear();
        king = null;
        if (plan.king()) {
            king = spawn(SnowmanKind.KING, 10, 15);
        }
        spawnMany(SnowmanKind.PLAIN, plan.plain());
        spawnMany(SnowmanKind.QUICK, plan.quick());
        spawnMany(SnowmanKind.BIG, plan.big());
        waveHits = king != null ? king.hitsLeft() : snowmen.stream().mapToInt(SnowmanEntity::hitsLeft).sum();
        level.playSound(null, center, plan.king() ? SoundEvents.RAVAGER_ROAR : SoundEvents.SNOW_GOLEM_AMBIENT, SoundSource.HOSTILE, 3.0F, 0.7F);
        LOGGER.info("Snowman fight: wave {} with {} snowmen", wave + 1, snowmen.size());
    }

    private void endWave(List<ServerPlayer> present) {
        ItemStack treat = TREATS.get(wave).get();
        for (ServerPlayer player : present) {
            // Snowballs first, or the treat would take the empty hand.
            Rewards.refillSnowballs(player, REFILL_TO);
            Rewards.give(player, treat.copy());
            Fighter fighter = fighters.get(player.getUUID());
            if (fighter.frozen) {
                thaw(player, fighter, WARMTH_AFTER_THAW);
            } else {
                fighter.warmth = Math.min(WARMTH, fighter.warmth + 2);
            }
        }
        wave++;
        pause = PAUSE;
        tell(Component.literal("Волна " + wave + " отбита! Передышка и угощение").withStyle(ChatFormatting.GREEN));
        level.playSound(null, center, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    private void lose(boolean everyoneLeft) {
        LOGGER.info("Snowman fight lost on wave {}", wave + 1);
        tell(Component.literal(everyoneLeft ? "Битва со снеговиками прервана: все ушли"
                : "Снеговики победили на волне " + (wave + 1) + ". Нажмите на горку, чтобы начать заново").withStyle(ChatFormatting.RED));
    }

    private void win(List<ServerPlayer> present) {
        LOGGER.info("Snowman fight won");
        String names = online().stream().map(player -> player.getName().getString()).collect(Collectors.joining(" и "));
        ItemStack crown = new ItemStack(WinterTale.ICE_CROWN_ITEM.get());
        crown.set(DataComponents.LORE, new ItemLore(List.of(
                line("Снежный король побеждён"), line(names), line(LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))))));
        tell(Component.literal("Снежный король побеждён! Его корона теперь ваша").withStyle(ChatFormatting.GOLD));
        tell(Component.literal("Попадания: " + online().stream()
                .map(player -> player.getName().getString() + " " + fighters.get(player.getUUID()).hits).collect(Collectors.joining(", ")))
                .withStyle(ChatFormatting.GRAY));
        for (ServerPlayer player : present) {
            Rewards.give(player, crown.copy());
            for (int i = 0; i < 3; i++) {
                Rewards.give(player, Rewards.night(level.getRandom()));
            }
            level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 2.5, player.getZ(), 120, 0.4, 0.4, 0.4, 0.2);
        }
        level.playSound(null, center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static Component line(String text) {
        return Component.literal(text).withStyle(style -> style.withColor(ChatFormatting.AQUA).withItalic(false));
    }

    private void cleanUp() {
        snowmen.forEach(SnowmanEntity::discard);
        bar.removeAllPlayers();
        fighters.values().forEach(SnowmanFight::dropDrift);
        for (ServerPlayer player : online()) {
            stick(player, false);
            player.setTicksFrozen(0);
        }
    }

    // ---- display

    private void updateBar(List<ServerPlayer> present) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
            if (!present.contains(player)) {
                bar.removePlayer(player);
            }
        }
        present.forEach(bar::addPlayer);
        boolean boss = king != null && pause == 0;
        // The clouds are drawn by StormSky; this dims the light under them.
        bar.setDarkenScreen(boss);
        bar.setName(Component.literal(boss ? "Снежный король" : "Волна " + (wave + 1) + " из " + LAST_WAVE));
        bar.setColor(boss && isKingAngry() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE);
        int left = boss ? king.hitsLeft() : snowmen.stream().mapToInt(SnowmanEntity::hitsLeft).sum();
        bar.setProgress(pause > 0 ? 1 : Mth.clamp((float) left / Math.max(1, waveHits), 0, 1));
    }

    private void showWarmth() {
        MutableComponent text = Component.empty();
        for (ServerPlayer player : present()) {
            Fighter fighter = fighters.get(player.getUUID());
            int warmth = Math.max(0, fighter.warmth);
            text.append(Component.literal(player.getName().getString() + " ").withStyle(ChatFormatting.WHITE))
                    .append(fighter.frozen ? Component.literal("❄ в сугробе").withStyle(ChatFormatting.AQUA)
                            : Component.literal("❤".repeat(warmth)).withStyle(ChatFormatting.RED))
                    .append(Component.literal("❤".repeat(fighter.frozen ? 0 : WARMTH - warmth) + "    ").withStyle(ChatFormatting.DARK_GRAY));
        }
        present().forEach(player -> Messages.overlay(player, text));
    }

    // ---- placing snowmen

    private void spawnMany(SnowmanKind kind, int forTwo) {
        double share = fighters.size() == 1 ? 0.6 : 1 + 0.35 * (fighters.size() - 2);
        int count = forTwo == 0 ? 0 : Math.max(1, (int) Math.round(forTwo * share));
        for (int i = 0; i < count; i++) {
            spawn(kind, 12, 17);
        }
    }

    private @Nullable SnowmanEntity spawn(SnowmanKind kind, int near, int far) {
        BlockPos spot = findSpot(near, far);
        if (spot == null) {
            return null;
        }
        SnowmanEntity snowman = new SnowmanEntity(WinterTale.SNOWMEN.get(kind).get(), level, kind);
        float yaw = (float) Math.toDegrees(Math.atan2(spot.getX() - center.getX(), center.getZ() - spot.getZ()));
        snowman.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0);
        snowman.setYHeadRot(yaw);
        int hits = kind == SnowmanKind.KING ? kind.hits / 2 + (Math.min(4, fighters.size()) - 1) * kind.hits / 2 : kind.hits;
        snowman.join(this, hits);
        level.addFreshEntity(snowman);
        snowmen.add(snowman);
        return snowman;
    }

    /** A free spot at the given distance around the heap, closer if there is no room. */
    private @Nullable BlockPos findSpot(int near, int far) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < 60; attempt++) {
            double distance = (near + random.nextDouble() * (far - near)) * (attempt < 30 ? 1 : 0.6);
            double angle = random.nextDouble() * Math.PI * 2;
            BlockPos column = center.offset((int) Math.round(Math.cos(angle) * distance), 0, (int) Math.round(Math.sin(angle) * distance));
            for (int step = 0; step <= 12; step++) {
                BlockPos pos = column.above(step % 2 == 0 ? step / 2 : -(step + 1) / 2);
                if (isFree(pos)) {
                    return pos;
                }
            }
        }
        return null;
    }

    private boolean isFree(BlockPos pos) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
            return false;
        }
        for (int i = 0; i < 3; i++) {
            BlockPos at = pos.above(i);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getFluidState(at).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
