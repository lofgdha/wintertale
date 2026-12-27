package dev.wintertale;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A snowman that throws snowballs. It swings visibly before every throw, so the ball can be dodged. */
public final class SnowmanEntity extends PathfinderMob {
    /** What it is doing; the client animates it. */
    public enum Act { CALM, RISE, WIND_UP, THROW, LIFT, CALL, MELT }

    public static final int RISE_TIME = 25;
    public static final int MELT_TIME = 24;
    public static final int LIFT_TIME = 36;
    public static final int THROW_TIME = 8;
    private static final int CALL_TIME = 36;
    private static final double RANGE = 20;
    private static final int LOST_SIGHT = 140;
    private static final double GIANT_FLIGHT = 34;

    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(SnowmanEntity.class, EntityDataSerializers.INT);
    /** Hits taken so far; a change plays the flinch. */
    private static final EntityDataAccessor<Integer> TAKEN = SynchedEntityData.defineId(SnowmanEntity.class, EntityDataSerializers.INT);

    private final SnowmanKind kind;

    private @Nullable SnowmanFight fight;
    private int hitsLeft;
    private int actAge;
    private int cooldown = 50;
    private int restless;
    private int unseen;
    private int volley;
    private int trick;

    // Client-side animation.
    private int actSince;
    private int hurtSince = -100;
    private float hopPhase;
    private float hopPhaseBefore;
    private float hopPower;

    public SnowmanEntity(EntityType<? extends SnowmanEntity> type, Level level, SnowmanKind kind) {
        super(type, level);
        this.kind = kind;
        this.hitsLeft = kind.hits;
        setPersistenceRequired();
    }

    static AttributeSupplier attributes(SnowmanKind kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.05).build();
    }

    void join(SnowmanFight joined, int hits) {
        fight = joined;
        hitsLeft = hits;
        cooldown = 30 + random.nextInt(50);
        act(Act.RISE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACT, 0);
        builder.define(TAKEN, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (ACT.equals(accessor)) {
            actSince = tickCount;
        } else if (TAKEN.equals(accessor) && tickCount > 0) {
            hurtSince = tickCount;
        }
    }

    public SnowmanKind kind() {
        return kind;
    }

    public Act act() {
        return Act.values()[entityData.get(ACT)];
    }

    private void act(Act act) {
        entityData.set(ACT, act.ordinal());
        actAge = 0;
    }

    public float actAge(float partialTick) {
        return tickCount - actSince + partialTick;
    }

    public float hurtAge(float partialTick) {
        return tickCount - hurtSince + partialTick;
    }

    public float hopPhase(float partialTick) {
        return Mth.lerp(partialTick, hopPhaseBefore, hopPhase);
    }

    public float hopPower() {
        return hopPower;
    }

    int hitsLeft() {
        return hitsLeft;
    }

    boolean isMelting() {
        return act() == Act.MELT;
    }

    boolean isSwinging() {
        return act() == Act.WIND_UP || act() == Act.LIFT || volley > 0;
    }

    /** One snowball from a player. Returns true if it was the last one needed. */
    boolean takeHit(Vec3 push) {
        if (isMelting()) {
            return false;
        }
        hitsLeft--;
        entityData.set(TAKEN, entityData.get(TAKEN) + 1);
        if (kind == SnowmanKind.PLAIN || kind == SnowmanKind.QUICK) {
            push(push.x * 0.25, 0.15, push.z * 0.25);
        }
        boolean down = hitsLeft <= 0;
        playSound(down ? SoundEvents.SNOW_GOLEM_DEATH : SoundEvents.SNOW_GOLEM_HURT, 1.0F, kind == SnowmanKind.KING ? 0.6F : 1.1F);
        if (down) {
            melt();
        }
        return down;
    }

    void melt() {
        getNavigation().stop();
        setGlowingTag(false);
        volley = 0;
        act(Act.MELT);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            double moved = Math.sqrt(Mth.square(getX() - xo) + Mth.square(getZ() - zo));
            hopPhaseBefore = hopPhase;
            hopPhase += (float) Math.min(moved, 0.5) * 3.2F / kind.scale;
            hopPower += ((float) Math.min(1, moved * 8) - hopPower) * 0.3F;
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        actAge++;
        switch (act()) {
            case RISE -> {
                level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + 0.1, getZ(), 4, getBbWidth() * 0.4, 0.05, getBbWidth() * 0.4, 0.02);
                if (actAge >= RISE_TIME) {
                    act(Act.CALM);
                }
            }
            case MELT -> {
                if (actAge >= MELT_TIME) {
                    level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + 0.3, getZ(), kind == SnowmanKind.KING ? 200 : 30,
                            getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0.05);
                    discard();
                }
            }
            default -> fight(level);
        }
    }

    private void fight(ServerLevel level) {
        ServerPlayer target = fight == null ? null : fight.targetOf(this);
        if (target == null) {
            getNavigation().stop();
            volley = 0;
            if (act() != Act.CALM) {
                act(Act.CALM);
            }
            return;
        }
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (act() != Act.CALM) {
            setYRot(getYHeadRot());
        }
        switch (act()) {
            case WIND_UP -> {
                if (actAge >= kind.windUp) {
                    throwAt(level, target);
                }
            }
            case THROW -> {
                if (actAge >= THROW_TIME) {
                    if (volley > 0) {
                        volley--;
                        throwAt(level, target);
                    } else {
                        act(Act.CALM);
                    }
                }
            }
            case LIFT -> {
                if (actAge >= LIFT_TIME) {
                    SnowmanBall.launch(level, fight, this, position().add(0, getBbHeight() + 1.0, 0), target.position(),
                            (int) GIANT_FLIGHT, true);
                    playSound(SoundEvents.SNOWBALL_THROW, 2.0F, 0.4F);
                    act(Act.THROW);
                }
            }
            case CALL -> {
                level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() * 0.8, getZ(), 6, 1.2, 0.6, 1.2, 0.05);
                if (actAge >= CALL_TIME) {
                    fight.callHelpers();
                    act(Act.CALM);
                }
            }
            default -> stroll(level, target);
        }
    }

    private void stroll(ServerLevel level, ServerPlayer target) {
        double distance = Math.sqrt(distanceToSqr(target));
        boolean sees = distance < RANGE && hasLineOfSight(target);
        unseen = sees ? 0 : unseen + 1;
        if (unseen > LOST_SIGHT) {
            unseen = 0;
            fight.relocate(this);
            act(Act.RISE);
            return;
        }
        // Too close to dodge: back off instead of throwing.
        boolean tooClose = distance < 4;
        if (tooClose && restless > 15) {
            restless = 0;
        }
        if (--restless <= 0 || getNavigation().isDone() && restless < 20) {
            restless = tooClose ? 15 : 40 + random.nextInt(40);
            double want = switch (kind) {
                case PLAIN -> 8 + random.nextInt(5);
                case QUICK -> 6 + random.nextInt(5);
                case BIG -> 7 + random.nextInt(3);
                case KING -> 10 + random.nextInt(5);
            };
            // Circle the target instead of queueing up in a line.
            double turn = (random.nextDouble() - 0.5) * (kind == SnowmanKind.QUICK ? 2.4 : 1.4);
            double angle = Math.atan2(getZ() - target.getZ(), getX() - target.getX()) + turn;
            getNavigation().moveTo(target.getX() + Math.cos(angle) * want, target.getY(), target.getZ() + Math.sin(angle) * want, 1.0);
        }
        if (--cooldown <= 0 && sees && !tooClose && fight.allowSwing()) {
            getNavigation().stop();
            restless = 0;
            startSwing();
        }
    }

    private void startSwing() {
        boolean angry = kind == SnowmanKind.KING && fight.isKingAngry();
        cooldown = switch (kind) {
            case PLAIN -> 45 + random.nextInt(35);
            case QUICK -> 30 + random.nextInt(25);
            case BIG -> 60 + random.nextInt(40);
            case KING -> angry ? 25 + random.nextInt(15) : 40 + random.nextInt(20);
        };
        if (kind == SnowmanKind.KING) {
            trick++;
            if (trick % 3 == 2) {
                playSound(SoundEvents.SNOW_GOLEM_AMBIENT, 2.0F, 0.4F);
                act(Act.LIFT);
                return;
            }
            if (trick % 5 == 0 && fight.wantsHelpers()) {
                playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 1.4F);
                act(Act.CALL);
                return;
            }
            volley = angry ? 4 : 2;
        }
        playSound(SoundEvents.SNOW_GOLEM_AMBIENT, 1.0F, kind == SnowmanKind.QUICK ? 1.6F : kind == SnowmanKind.PLAIN ? 1.2F : 0.7F);
        act(Act.WIND_UP);
    }

    /** The ball goes where the target is right now: a step aside is enough. */
    private void throwAt(ServerLevel level, ServerPlayer target) {
        double yaw = Math.toRadians(getYHeadRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 from = position().add(forward.scale(getBbWidth() * 0.6)).add(-forward.z * getBbWidth() * 0.45, getBbHeight() * 0.8, forward.x * getBbWidth() * 0.45);
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0);
        int flight = Math.max(4, (int) Math.round(from.distanceTo(to) / kind.ballSpeed));
        int side = kind == SnowmanKind.BIG ? 1 : 0;
        for (int i = -side; i <= side; i++) {
            Vec3 aim = to.subtract(from).yRot((float) Math.toRadians(13 * i)).add(from);
            SnowmanBall.launch(level, fight, this, from, aim, flight, false);
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.HOSTILE, 1.0F, 0.6F + random.nextFloat() * 0.2F);
        act(Act.THROW);
    }

    /** Only snowballs count; the fight itself keeps score of them. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isMelting() && super.isPickable();
    }
}
