package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A two-seat sled. It steers like a boat, but glides on snow and ice and climbs single blocks. */
public final class SledEntity extends AbstractBoat {
    /** The share of speed kept every tick. Top speed is roughly 0.04 / (1 - grip) blocks per tick. */
    private static final float SNOW = 0.945F;
    private static final float GROUND = 0.75F;

    public SledEntity(EntityType<? extends SledEntity> type, Level level) {
        super(type, level, () -> WinterTale.SLED_ITEM.get());
    }

    @Override
    protected double rideHeight(EntityDimensions dimensions) {
        return 0.4;
    }

    @Override
    public float maxUpStep() {
        return 1.05F;
    }

    @Override
    public float getGroundFriction() {
        float vanilla = super.getGroundFriction();
        // Zero means that nothing is underneath; the boat logic relies on it to tell air from ground.
        return vanilla <= 0 ? vanilla : isOnSnow() ? SNOW : GROUND;
    }

    private boolean isOnSnow() {
        BlockPos pos = BlockPos.containing(getX(), getY() - 0.05, getZ());
        return isSnowy(level().getBlockState(pos)) || isSnowy(level().getBlockState(pos.above()));
    }

    private static boolean isSnowy(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(WinterTale.FIGHT_SNOW.get()) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        if (level().isClientSide() && motion.horizontalDistanceSqr() > 0.02 && isOnSnow()) {
            for (int i = 0; i < 3; i++) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getX() + random.nextGaussian() * 0.5, getY() + 0.1,
                        getZ() + random.nextGaussian() * 0.5, -motion.x * 0.2, 0.05, -motion.z * 0.2);
            }
        }
    }
}
