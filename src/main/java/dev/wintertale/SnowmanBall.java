package dev.wintertale;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A snowball thrown by a snowman. It takes warmth in the fight and never real health. */
public final class SnowmanBall extends ThrowableItemProjectile {
    static final double SPLASH = 2.6;
    private static final double GRAVITY = 0.03;
    private static final double DRAG = 0.99;
    private static final int MAX_AGE = 200;

    private @Nullable SnowmanFight fight;
    private @Nullable Vec3 mark;

    public SnowmanBall(EntityType<? extends SnowmanBall> type, Level level) {
        super(type, level);
    }

    /** Aims so that the ball comes down on the target after the given number of ticks. */
    static void launch(ServerLevel level, SnowmanFight fight, SnowmanEntity owner, Vec3 from, Vec3 to, int flight, boolean giant) {
        SnowmanBall ball = new SnowmanBall(giant ? WinterTale.GIANT_BALL.get() : WinterTale.SNOWMAN_BALL.get(), level);
        ball.fight = fight;
        ball.mark = giant ? to : null;
        ball.setOwner(owner);
        ball.setPos(from);
        double reach = 0;
        double share = 1;
        double sink = 0;
        double fall = 0;
        for (int i = 0; i < flight; i++) {
            fall = (fall + GRAVITY) * DRAG;
            share *= DRAG;
            reach += share;
            sink += fall;
        }
        ball.setDeltaMovement((to.x - from.x) / reach, (to.y - from.y + sink) / reach, (to.z - from.z) / reach);
        level.addFreshEntity(ball);
    }

    private boolean isGiant() {
        return getType() == WinterTale.GIANT_BALL.get();
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SNOWBALL;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target instanceof Player && super.canHitEntity(target)
                && (fight == null || target instanceof ServerPlayer player && fight.canBeHit(player));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel && !isRemoved()) {
            if (tickCount > MAX_AGE) {
                discard();
            } else if (mark != null && tickCount % 2 == 0) {
                // A ring on the ground shows where the giant ball is going to land.
                for (int i = 0; i < 16; i++) {
                    double angle = Math.PI * 2 * i / 16;
                    serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mark.x + Math.cos(angle) * SPLASH, mark.y + 0.1,
                            mark.z + Math.sin(angle) * SPLASH, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 at = result.getLocation();
        if (fight != null && isGiant()) {
            fight.splash(at, SPLASH);
        } else if (fight != null && result instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer player) {
            fight.hitPlayer(player);
        }
        serverLevel.sendParticles(ParticleTypes.ITEM_SNOWBALL, at.x, at.y + 0.1, at.z, isGiant() ? 120 : 12,
                isGiant() ? 1.2 : 0.15, isGiant() ? 0.4 : 0.15, isGiant() ? 1.2 : 0.15, 0.1);
        serverLevel.playSound(null, at.x, at.y, at.z, SoundEvents.SNOW_BREAK, SoundSource.HOSTILE, isGiant() ? 1.5F : 0.7F, isGiant() ? 0.5F : 1.0F);
        discard();
    }
}
