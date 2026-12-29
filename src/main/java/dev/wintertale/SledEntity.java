package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * A two-seat sled. It steers like a boat, but brings its own winter: snow is laid in front of the runners and water freezes,
 * so it is just as fast in a desert as in the mountains. Everything melts behind it.
 */
public final class SledEntity extends AbstractBoat {
    /** The share of speed kept every tick. Top speed is roughly 0.04 / (1 - grip) blocks per tick. */
    private static final float GRIP = 0.945F;
    /** A boat brakes hard in the air; a sled should fly. */
    private static final double AIR = 0.985 / 0.9;
    private static final double TOP_SPEED = 0.95;
    private static final double JUMP = 0.36;
    private static final int JUMP_PAUSE = 12;
    /** Blocks laid in front, enough for the slower road from the server to the player who steers. */
    private static final int AHEAD = 5;
    private static final int BELLS_EVERY = 12;
    private static final double REAR_SEAT = 0.42;

    private double lastX = Double.NaN;
    private double lastZ;
    private int jumpPause;

    public SledEntity(EntityType<? extends SledEntity> type, Level level) {
        super(type, level, () -> WinterTale.SLED_ITEM.get());
    }

    @Override
    protected double rideHeight(EntityDimensions dimensions) {
        return 0.4;
    }

    /** Whoever sits behind is raised to see the road over the driver's head. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        Vec3 seat = super.getPassengerAttachmentPoint(passenger, dimensions, scale);
        return getPassengers().indexOf(passenger) > 0 ? seat.add(0, REAR_SEAT, 0) : seat;
    }

    @Override
    public float maxUpStep() {
        return 1.05F;
    }

    @Override
    public float getGroundFriction() {
        float vanilla = super.getGroundFriction();
        // Zero means that nothing is underneath; the boat logic relies on it to tell air from ground.
        return vanilla <= 0 ? vanilla : GRIP;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel) {
            winter(serverLevel);
        } else {
            glide();
        }
    }

    /** Runs where the sled is steered from, on the driver's computer. */
    private void glide() {
        Vec3 motion = getDeltaMovement();
        jumpPause = Math.max(0, jumpPause - 1);
        if (getControllingPassenger() instanceof Player driver && driver.isLocalPlayer()) {
            if (super.getGroundFriction() <= 0 && !isInWater()) {
                double speed = motion.horizontalDistance();
                double keep = speed < 0.01 ? 1 : Math.min(AIR, Math.max(1, TOP_SPEED / speed));
                motion = new Vec3(motion.x * keep, motion.y, motion.z * keep);
                setDeltaMovement(motion);
            } else if (onGround() && driver.isJumping() && jumpPause == 0) {
                jumpPause = JUMP_PAUSE;
                motion = new Vec3(motion.x, JUMP, motion.z);
                setDeltaMovement(motion);
            }
        }
        double moved = Math.hypot(getX() - xo, getZ() - zo);
        for (int i = 0; i < Math.min(8, (int) (moved * 10)); i++) {
            level().addParticle(ParticleTypes.SNOWFLAKE, getX() + random.nextGaussian() * 0.5, getY() + 0.1,
                    getZ() + random.nextGaussian() * 0.5, -motion.x * 0.2, 0.05, -motion.z * 0.2);
        }
    }

    private void winter(ServerLevel level) {
        double dx = Double.isNaN(lastX) ? 0 : getX() - lastX;
        double dz = Double.isNaN(lastX) ? 0 : getZ() - lastZ;
        lastX = getX();
        lastZ = getZ();
        if (!(getControllingPassenger() instanceof Player driver) || !driver.mayBuild()) {
            return;
        }
        double speed = Math.hypot(dx, dz);
        if (speed < 0.02 || speed > 3) {
            cover(level, getX(), getZ());
            return;
        }
        double fx = dx / speed;
        double fz = dz / speed;
        for (int ahead = 0; ahead <= AHEAD; ahead++) {
            for (int side = -1; side <= 1; side++) {
                cover(level, getX() + fx * ahead - fz * side, getZ() + fz * ahead + fx * side);
            }
        }
        if (speed > 0.25 && tickCount % BELLS_EVERY == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.2F,
                    tickCount / BELLS_EVERY % 2 == 0 ? 1.6F : 1.9F);
        }
    }

    /** Puts snow on the ground of a column or ice on its water. Only air is filled, so plants and buildings stay. */
    private void cover(ServerLevel level, double x, double z) {
        BlockState snow = WinterTale.FIGHT_SNOW.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(getY() + 0.1) + 1, Mth.floor(z));
        for (int step = 0; step < 6; step++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.WATER)) {
                BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
                if (state.getFluidState().isSource() && level.getBlockState(pos.above()).isAir()
                        && level.isUnobstructed(ice, pos, CollisionContext.empty())) {
                    level.setBlockAndUpdate(pos, ice);
                    level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + random.nextInt(60));
                }
                return;
            }
            if (!state.isAir()) {
                return;
            }
            if (snow.canSurvive(level, pos)) {
                level.setBlock(pos, snow, Block.UPDATE_CLIENTS);
                return;
            }
        }
    }
}
