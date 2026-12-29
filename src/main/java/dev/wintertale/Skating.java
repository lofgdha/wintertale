package dev.wintertale;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/** Skates freeze water under the feet, and two skaters may take hands, glide together and spin. */
public final class Skating {
    public static final int SPIN_TIME = 80;
    private static final int RADIUS = 3;
    private static final double LET_GO = 6;
    private static final double MOVING = 0.06;
    private static final Identifier ON_ICE = Identifier.fromNamespaceAndPath(WinterTale.MODID, "skates_on_ice");
    private static final AttributeModifier FAST = new AttributeModifier(ON_ICE, 0.7, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

    /** The chorus of "Jingle Bells" (1857): a note block tone and its length in ticks. */
    private static final int[][] SONG = {
            {10, 6}, {10, 6}, {10, 12}, {10, 6}, {10, 6}, {10, 12}, {10, 6}, {13, 6}, {6, 9}, {8, 3}, {10, 24},
            {11, 6}, {11, 6}, {11, 9}, {11, 3}, {11, 6}, {10, 6}, {10, 6}, {10, 3}, {10, 3}, {10, 6}, {8, 6}, {8, 6}, {10, 6}, {8, 12}, {13, 12},
            {10, 6}, {10, 6}, {10, 12}, {10, 6}, {10, 6}, {10, 12}, {10, 6}, {13, 6}, {6, 9}, {8, 3}, {10, 24},
            {11, 6}, {11, 6}, {11, 9}, {11, 3}, {11, 6}, {10, 6}, {10, 6}, {10, 3}, {10, 3}, {13, 6}, {13, 6}, {11, 6}, {8, 6}, {6, 24}};

    private static final class Tune {
        private int note;
        private int wait;
        private Vec3 last = Vec3.ZERO;
    }

    private static final Map<UUID, Tune> TUNES = new HashMap<>();

    private Skating() {}

    public static boolean wearsSkates(Player player) {
        return player.getItemBySlot(EquipmentSlot.FEET).is(WinterTale.SKATES.get());
    }

    public static boolean isOnIce(Player player) {
        return player.level().getBlockState(BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ())).is(BlockTags.ICE);
    }

    public static Duet duet(Player player) {
        return player.getData(WinterTale.DUET.get());
    }

    static void clear() {
        TUNES.clear();
    }

    /** An empty hand on another skater: first take hands, then spin. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || player.isShiftKeyDown()
                || !(event.getTarget() instanceof Player other) || !wearsSkates(player) || !wearsSkates(other)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(player instanceof ServerPlayer first) || !(other instanceof ServerPlayer second)) {
            return;
        }
        long now = first.level().getGameTime();
        if (duet(first).partner() == second.getId()) {
            if (duet(first).spinUntil() < now) {
                join(first, second, now + SPIN_TIME);
                first.level().playSound(null, first.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.2F);
            }
            return;
        }
        letGo(first);
        letGo(second);
        join(first, second, 0);
        first.level().sendParticles(ParticleTypes.HEART, (first.getX() + second.getX()) / 2, first.getY() + 1.6, (first.getZ() + second.getZ()) / 2, 5, 0.4, 0.3, 0.4, 0);
        Component hint = Component.literal("Вы взялись за руки. Ещё клик: пируэт, присесть: отпустить").withStyle(ChatFormatting.LIGHT_PURPLE);
        Messages.overlay(first, hint);
        Messages.overlay(second, hint);
    }

    private static void join(ServerPlayer first, ServerPlayer second, long spinUntil) {
        first.setData(WinterTale.DUET.get(), new Duet(second.getId(), spinUntil));
        second.setData(WinterTale.DUET.get(), new Duet(first.getId(), spinUntil));
    }

    private static void letGo(ServerPlayer player) {
        ServerPlayer partner = partner(player);
        if (partner != null && duet(partner).partner() == player.getId()) {
            partner.setData(WinterTale.DUET.get(), Duet.ALONE);
        }
        if (!duet(player).isAlone()) {
            player.setData(WinterTale.DUET.get(), Duet.ALONE);
        }
        TUNES.remove(player.getUUID());
    }

    private static @Nullable ServerPlayer partner(ServerPlayer player) {
        Duet duet = duet(player);
        return !duet.isAlone() && player.level().getEntity(duet.partner()) instanceof ServerPlayer partner ? partner : null;
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            boolean skates = wearsSkates(player) && !player.isSpectator();
            if (skates && !player.isPassenger()) {
                freeze(player.level(), player);
            }
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                boolean fast = skates && isOnIce(player);
                if (fast && !speed.hasModifier(ON_ICE)) {
                    speed.addTransientModifier(FAST);
                } else if (!fast && speed.hasModifier(ON_ICE) && (!skates || player.onGround())) {
                    speed.removeModifier(ON_ICE);
                }
            }
            if (!duet(player).isAlone()) {
                together(player);
            }
        }
    }

    /** Like Frost Walker, but the ice also stays firm for as long as somebody stands on it. */
    private static void freeze(ServerLevel level, ServerPlayer player) {
        if (!player.mayBuild() || player.isInWater()) {
            return;
        }
        BlockPos feet = BlockPos.containing(player.getX(), player.getY() + 0.2, player.getZ()).below();
        int deepest = player.onGround() ? 0 : 1;
        for (int down = 0; down <= deepest; down++) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    if (x * x + z * z > RADIUS * RADIUS + 1) {
                        continue;
                    }
                    BlockPos pos = feet.offset(x, -down, z);
                    BlockState state = level.getBlockState(pos);
                    BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
                    if (state.is(Blocks.FROSTED_ICE)) {
                        if (state.getValue(FrostedIceBlock.AGE) > 0) {
                            level.setBlock(pos, ice, Block.UPDATE_CLIENTS);
                        }
                    } else if (state.is(Blocks.WATER) && state.getFluidState().isSource() && level.getBlockState(pos.above()).isAir()
                            && level.isUnobstructed(ice, pos, CollisionContext.empty())) {
                        level.setBlockAndUpdate(pos, ice);
                    }
                }
            }
        }
    }

    private static void together(ServerPlayer player) {
        ServerPlayer partner = partner(player);
        if (partner == null || !partner.isAlive() || !player.isAlive() || !wearsSkates(player) || !wearsSkates(partner)
                || player.isShiftKeyDown() || partner.isShiftKeyDown() || player.isPassenger() || partner.isPassenger()
                || player.distanceTo(partner) > LET_GO) {
            letGo(player);
            return;
        }
        // The rest is done once for the two of them.
        if (player.getId() > partner.getId()) {
            return;
        }
        ServerLevel level = player.level();
        Vec3 middle = player.position().add(partner.position()).scale(0.5);
        Tune tune = TUNES.computeIfAbsent(player.getUUID(), id -> new Tune());
        boolean moving = middle.subtract(tune.last).horizontalDistance() > MOVING;
        tune.last = middle;
        long left = duet(player).spinUntil() - level.getGameTime();
        if (left > 0) {
            spin(level, middle, (int) left);
        } else if (left == 0) {
            level.sendParticles(ParticleTypes.FIREWORK, middle.x, middle.y + 1.2, middle.z, 60, 0.2, 0.3, 0.2, 0.15);
            level.sendParticles(ParticleTypes.HEART, middle.x, middle.y + 1.8, middle.z, 8, 0.6, 0.3, 0.6, 0);
        }
        if (moving || left > 0) {
            play(level, middle, tune);
        }
        if (level.getGameTime() % 5 == 0 && (moving || left > 0)) {
            boolean dark = level.getMaxLocalRawBrightness(BlockPos.containing(middle.x, middle.y + 1, middle.z)) < 8 || !level.isBrightOutside();
            level.sendParticles(dark ? ParticleTypes.END_ROD : ParticleTypes.SNOWFLAKE, middle.x, middle.y + 1.3, middle.z, dark ? 2 : 4, 1.3, 0.7, 1.3, 0.01);
        }
    }

    /** Two ribbons of snow winding up around the couple. */
    private static void spin(ServerLevel level, Vec3 middle, int left) {
        double angle = left * 0.35;
        double height = 2.4 * (1 - (double) left / SPIN_TIME);
        for (int side = 0; side < 2; side++) {
            double turn = angle + Math.PI * side;
            level.sendParticles(ParticleTypes.END_ROD, middle.x + Math.cos(turn) * 1.5, middle.y + 0.2 + height, middle.z + Math.sin(turn) * 1.5, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.SNOWFLAKE, middle.x + Math.cos(turn) * 1.3, middle.y + 0.1, middle.z + Math.sin(turn) * 1.3, 3, 0.1, 0.05, 0.1, 0.03);
        }
    }

    private static void play(ServerLevel level, Vec3 at, Tune tune) {
        if (tune.wait-- > 0) {
            return;
        }
        int[] note = SONG[tune.note];
        level.playSound(null, at.x, at.y + 1, at.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.45F, (float) Math.pow(2, (note[0] - 12) / 12.0));
        tune.wait = note[1] - 1;
        tune.note = (tune.note + 1) % SONG.length;
    }
}
