package dev.wintertale;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Quaternionf;

/** A ball of snow that grows while it is rolled, twice as fast when two players push. Two grown balls make a snowman. */
public final class SnowLump extends Entity {
    static final float START = 0.35F;
    static final float GROWN = 0.8F;
    private static final float LARGEST = 1.0F;
    /** Size gained per block, by one player. */
    private static final float GROWTH = 0.035F;
    /** Ticks between a step of a player and the moment that player sees the ball answer. */
    private static final double DELAY = 5;
    private static final double FRICTION = 0.78;
    private static final double GRAVITY = 0.06;

    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(SnowLump.class, EntityDataSerializers.FLOAT);

    /** How the ball has turned so far; only for drawing. */
    public final Quaternionf roll = new Quaternionf();
    public final Quaternionf rollBefore = new Quaternionf();
    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);
    private double lastX = Double.NaN;
    private double lastZ;
    private float sounded;

    public SnowLump(EntityType<? extends SnowLump> type, Level level) {
        super(type, level);
    }

    /** A sneaking click with a snowball on the ground starts a ball. */
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || !event.getItemStack().is(Items.SNOWBALL) || !player.mayBuild()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel() instanceof ServerLevel level) {
            BlockPos pos = event.getPos().relative(event.getFace() == null ? Direction.UP : event.getFace());
            SnowLump lump = new SnowLump(WinterTale.SNOW_LUMP.get(), level);
            lump.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            level.addFreshEntity(lump);
            event.getItemStack().consume(1, player);
            level.playSound(null, pos, SoundEvents.SNOW_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
            Messages.overlay(player, Component.literal("Толкайте ком, и он вырастет. Вдвоём быстрее!").withStyle(ChatFormatting.AQUA));
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SIZE, START);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SIZE.equals(accessor)) {
            refreshDimensions();
        }
    }

    public float size() {
        return entityData.get(SIZE);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(size(), size());
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel) {
            tickServer(serverLevel);
        } else {
            interpolation.interpolate();
            turn();
        }
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return interpolation;
    }

    private void turn() {
        double dx = Double.isNaN(lastX) ? 0 : getX() - lastX;
        double dz = Double.isNaN(lastX) ? 0 : getZ() - lastZ;
        lastX = getX();
        lastZ = getZ();
        rollBefore.set(roll);
        double moved = Math.hypot(dx, dz);
        if (moved > 0.001 && moved < 3) {
            // Turns about the horizontal axis across the way it goes, applied in the world's frame.
            roll.premul(new Quaternionf().rotateAxis((float) (moved / (size() / 2)), (float) (dz / moved), 0, (float) (-dx / moved)));
        }
    }

    private void tickServer(ServerLevel level) {
        List<Player> near = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3), player -> !player.isSpectator());
        Vec3 motion = getDeltaMovement();
        for (Player player : near) {
            motion = pushedBy(player, motion);
        }
        setDeltaMovement(motion.add(0, -GRAVITY, 0));
        double x = getX();
        double z = getZ();
        move(MoverType.SELF, getDeltaMovement());
        Vec3 after = getDeltaMovement();
        setDeltaMovement(after.x * FRICTION, onGround() ? 0 : after.y * 0.98, after.z * FRICTION);
        double moved = Math.hypot(getX() - x, getZ() - z);
        if (moved > 0.01 && onGround() && size() < LARGEST) {
            float before = size();
            entityData.set(SIZE, Math.min(LARGEST, before + (float) moved * GROWTH * Math.min(2, Math.max(1, near.size()))));
            refreshDimensions();
            tell(near, before);
        }
        if (moved > 0.03 && (sounded += (float) moved) > 1) {
            sounded = 0;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SNOW_STEP, SoundSource.BLOCKS, 0.7F, 0.8F);
            level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + 0.1, getZ(), 4, size() * 0.3, 0.05, size() * 0.3, 0.02);
        }
        if (size() >= GROWN) {
            meet(level);
        }
    }

    /**
     * The ball keeps the pace of whoever pushes it. Players see it a few ticks late, so on the server it has to run a little
     * ahead, or it would seem to hide under their feet.
     */
    private Vec3 pushedBy(Player player, Vec3 motion) {
        Vec3 away = position().subtract(player.position()).multiply(1, 0, 1);
        double distance = Math.max(0.01, away.length());
        away = away.scale(1 / distance);
        Vec3 walk = player.getKnownMovement().multiply(1, 0, 1);
        double pace = Math.min(0.5, walk.dot(away));
        double gap = distance - (player.getBbWidth() + size()) / 2;
        double wanted = 0.05 + Math.max(0, pace) * DELAY;
        if (gap > wanted || Math.abs(player.getY() - getY()) > 1.5 || pace <= 0.02 && gap > 0) {
            return motion;
        }
        Vec3 along = pace > 0.02 ? walk.normalize().scale(0.8).add(away.scale(0.2)).normalize() : away;
        double speed = Math.max(0, pace) + (wanted - gap) * 0.18;
        return motion.dot(along) >= speed ? motion : along.scale(speed);
    }

    private void tell(List<Player> near, float before) {
        int done = Mth.floor((size() - START) / (GROWN - START) * 10);
        if (done != Mth.floor((before - START) / (GROWN - START) * 10)) {
            Component text = done >= 10 ? Component.literal("Ком готов! Подкатите его к другому кому или к снеговику").withStyle(ChatFormatting.GREEN)
                    : Component.literal("Ком растёт: " + done * 10 + "%").withStyle(ChatFormatting.AQUA);
            near.forEach(player -> Messages.overlay(player, text));
        }
    }

    private void meet(ServerLevel level) {
        for (SnowFriend friend : level.getEntitiesOfClass(SnowFriend.class, getBoundingBox().inflate(0.3))) {
            if (friend.addBall()) {
                vanish(level);
                return;
            }
        }
        for (SnowLump other : level.getEntitiesOfClass(SnowLump.class, getBoundingBox().inflate(0.2))) {
            if (other != this && !other.isRemoved() && other.size() >= GROWN) {
                SnowFriend friend = new SnowFriend(WinterTale.SNOW_FRIEND.get(), level);
                Player nearest = level.getNearestPlayer(other, 16);
                float yaw = nearest == null ? 0 : (float) Math.toDegrees(Math.atan2(other.getX() - nearest.getX(), nearest.getZ() - other.getZ()));
                friend.snapTo(other.getX(), other.getY(), other.getZ(), yaw, 0);
                friend.setYHeadRot(yaw);
                friend.setYBodyRot(yaw);
                level.addFreshEntity(friend);
                friend.celebrate("Остался ещё один ком: голова!");
                other.vanish(level);
                vanish(level);
                return;
            }
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + size() / 2, getZ(), 30, 0.3, 0.3, 0.3, 0.05);
        discard();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player && player.mayBuild()) {
            if (!player.isCreative()) {
                spawnAtLocation(level, new ItemStack(Items.SNOWBALL, Math.max(1, Math.round(size() * 6))));
            }
            level.playSound(null, blockPosition(), SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
            vanish(level);
            return true;
        }
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        entityData.set(SIZE, Mth.clamp(input.getFloatOr("size", START), START, LARGEST));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putFloat("size", size());
    }
}
