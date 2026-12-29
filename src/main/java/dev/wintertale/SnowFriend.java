package dev.wintertale;

import java.util.Comparator;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import org.jspecify.annotations.Nullable;

/** The snowman the players have built. Dressed up, it comes alive: greets them, is happy with them and guards the house. */
public final class SnowFriend extends PathfinderMob {
    public enum Act { CALM, WAVE, CHEER, THROW }

    public static final int COAL = 1;
    public static final int CARROT = 2;
    public static final int STICKS = 4;
    public static final int BUCKET = 8;
    private static final int ALIVE = COAL | CARROT | STICKS;
    public static final int NO_SCARF = -1;

    public static final int WAVE_TIME = 50;
    public static final int CHEER_TIME = 60;
    public static final int THROW_TIME = 14;
    private static final int THROW_AT = 7;
    private static final double GREETING = 7;
    private static final int GREET_AGAIN = 60 * 20;
    private static final double GUARD = 16;
    private static final float DAMAGE = 3;

    private static final EntityDataAccessor<Integer> BALLS = SynchedEntityData.defineId(SnowFriend.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PARTS = SynchedEntityData.defineId(SnowFriend.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SCARF = SynchedEntityData.defineId(SnowFriend.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(SnowFriend.class, EntityDataSerializers.INT);

    private int actAge;
    private int actSince;
    private int greeted;
    private int reload;
    private @Nullable LivingEntity prey;

    public SnowFriend(EntityType<? extends SnowFriend> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    static AttributeSupplier attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).build();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BALLS, 2);
        builder.define(PARTS, 0);
        builder.define(SCARF, NO_SCARF);
        builder.define(ACT, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (ACT.equals(accessor)) {
            actSince = tickCount;
        }
    }

    public int balls() {
        return entityData.get(BALLS);
    }

    public boolean has(int part) {
        return (entityData.get(PARTS) & part) == part;
    }

    public int scarf() {
        return entityData.get(SCARF);
    }

    public boolean isLively() {
        return balls() == 3 && has(ALIVE);
    }

    public Act act() {
        return Act.values()[entityData.get(ACT)];
    }

    public float actAge(float partialTick) {
        return tickCount - actSince + partialTick;
    }

    private void act(Act act) {
        entityData.set(ACT, act.ordinal());
        actAge = 0;
    }

    // ---- building

    boolean addBall() {
        if (balls() >= 3) {
            return false;
        }
        entityData.set(BALLS, balls() + 1);
        celebrate("Теперь нарядите: уголь, морковка, палка. Ещё можно ведро и шерсть на шарф");
        return true;
    }

    void celebrate(String text) {
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + balls() * 0.55, getZ(), 40, 0.4, 0.3, 0.4, 0.05);
            playSound(SoundEvents.SNOW_PLACE, 1.0F, 0.8F);
            for (Player player : serverLevel.getEntitiesOfClass(Player.class, getBoundingBox().inflate(10))) {
                Messages.overlay(player, Component.literal(text).withStyle(ChatFormatting.AQUA));
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int part = stack.is(Items.COAL) || stack.is(Items.CHARCOAL) ? COAL : stack.is(Items.CARROT) ? CARROT : stack.is(Items.STICK) ? STICKS
                : stack.is(Items.BUCKET) ? BUCKET : 0;
        int wool = wool(stack);
        if (part == 0 && wool == NO_SCARF) {
            if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && isLively()) {
                if (!level().isClientSide() && act() == Act.CALM) {
                    act(Act.CHEER);
                }
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }
        if (balls() < 3 || part != 0 && has(part) || wool != NO_SCARF && wool == scarf()) {
            return InteractionResult.PASS;
        }
        if (level() instanceof ServerLevel serverLevel) {
            boolean wasLively = isLively();
            if (part != 0) {
                entityData.set(PARTS, entityData.get(PARTS) | part);
            } else {
                if (scarf() != NO_SCARF) {
                    spawnAtLocation(serverLevel, scarfItem());
                }
                entityData.set(SCARF, wool);
            }
            stack.consume(1, player);
            playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0F, 1.0F);
            if (!wasLively && isLively()) {
                serverLevel.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 1.4, getZ(), 80, 0.3, 0.5, 0.3, 0.12);
                playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.5F);
                celebrate("Снеговик ожил! Можно дать ему имя биркой");
                greeted = GREET_AGAIN;
                act(Act.WAVE);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static int wool(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        for (DyeColor color : DyeColor.values()) {
            if (id.equals(Identifier.withDefaultNamespace(color.getName() + "_wool"))) {
                return color.getId();
            }
        }
        return NO_SCARF;
    }

    private ItemStack scarfItem() {
        Item wool = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(DyeColor.byId(scarf()).getName() + "_wool"));
        return new ItemStack(wool);
    }

    /** Only a sneaking player takes it apart, so nobody ruins it by accident. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (!(source.getEntity() instanceof Player player) || source.getDirectEntity() != player || !player.mayBuild()) {
            return false;
        }
        if (!player.isShiftKeyDown()) {
            Messages.overlay(player, Component.literal("Чтобы разобрать снеговика, присядьте и ударьте").withStyle(ChatFormatting.YELLOW));
            return false;
        }
        spawnAtLocation(level, new ItemStack(Items.SNOWBALL, 4 * balls()));
        Item[] items = {Items.COAL, Items.CARROT, Items.STICK, Items.BUCKET};
        for (int i = 0; i < items.length; i++) {
            if (has(1 << i)) {
                spawnAtLocation(level, new ItemStack(items[i]));
            }
        }
        if (scarf() != NO_SCARF) {
            spawnAtLocation(level, scarfItem());
        }
        level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + 1, getZ(), 80, 0.4, 0.7, 0.4, 0.05);
        playSound(SoundEvents.SNOW_BREAK, 1.0F, 0.7F);
        discard();
        return true;
    }

    // ---- being alive

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!isLively()) {
            return;
        }
        actAge++;
        greeted = Math.max(0, greeted - 1);
        reload = Math.max(0, reload - 1);
        Player player = level.getNearestPlayer(this, 12);
        if (act() == Act.THROW) {
            if (prey != null && prey.isAlive()) {
                getLookControl().setLookAt(prey, 40, 40);
                if (actAge == THROW_AT) {
                    throwAt(level, prey);
                }
            }
        } else if (player != null) {
            getLookControl().setLookAt(player, 10, 30);
        }
        if (act() == Act.WAVE && actAge >= WAVE_TIME || act() == Act.CHEER && actAge >= CHEER_TIME || act() == Act.THROW && actAge >= THROW_TIME) {
            act(Act.CALM);
        }
        if (act() != Act.CALM) {
            return;
        }
        if (reload == 0) {
            reload = 24 + random.nextInt(12);
            prey = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GUARD, 6, GUARD),
                    mob -> mob instanceof Enemy && !(mob instanceof SnowmanEntity) && mob.isAlive() && hasLineOfSight(mob))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (prey != null) {
                act(Act.THROW);
                return;
            }
            if (player != null && !Skating.duet(player).isAlone()) {
                act(Act.CHEER);
                return;
            }
        }
        if (player != null && greeted == 0 && distanceTo(player) < GREETING) {
            greeted = GREET_AGAIN;
            playSound(SoundEvents.SNOW_GOLEM_AMBIENT, 1.0F, 1.4F);
            act(Act.WAVE);
        }
    }

    private void throwAt(ServerLevel level, LivingEntity target) {
        Snowball ball = new Snowball(level, this, new ItemStack(Items.SNOWBALL));
        Vec3 from = ball.position();
        double dx = target.getX() - from.x;
        double dz = target.getZ() - from.z;
        double flat = Math.hypot(dx, dz);
        ball.shoot(dx, target.getY(0.6) - from.y + flat * 0.09, dz, 1.5F, 2.0F);
        level.addFreshEntity(ball);
        playSound(SoundEvents.SNOWBALL_THROW, 1.0F, 0.7F);
    }

    /** An ordinary snowball does not hurt, one from a guard does. */
    static void onImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().getOwner() instanceof SnowFriend friend && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target && target instanceof Enemy && target.level() instanceof ServerLevel level) {
            target.hurtServer(level, level.damageSources().thrown(event.getProjectile(), friend), DAMAGE);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("balls", balls());
        output.putInt("parts", entityData.get(PARTS));
        output.putInt("scarf", scarf());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(BALLS, Math.clamp(input.getIntOr("balls", 2), 2, 3));
        entityData.set(PARTS, input.getIntOr("parts", 0) & 15);
        entityData.set(SCARF, Math.clamp(input.getIntOr("scarf", NO_SCARF), NO_SCARF, 15));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }
}
