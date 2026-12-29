package dev.wintertale.client;

import dev.wintertale.Duet;
import dev.wintertale.Skating;
import dev.wintertale.WinterTale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;

/** Keeps a skating couple side by side and points their hands at each other. Every player moves only themselves. */
public final class SkatingClient {
    /** Where the arms point, in radians from the front of the body, or NaN for an arm that is free. */
    public record Hands(float right, float left, float lift) {}

    public static final ContextKey<Hands> HANDS = new ContextKey<>(Identifier.fromNamespaceAndPath(WinterTale.MODID, "hands"));

    private static final double NEAR = 0.95;
    private static final double FAR = 1.35;
    private static final double CIRCLE = 0.72;
    private static final double SPIN_SPEED = 0.3;

    private SkatingClient() {}

    static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        Player me = minecraft.player;
        if (me == null || minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        Duet duet = Skating.duet(me);
        Entity partner = duet.isAlone() ? null : minecraft.level.getEntity(duet.partner());
        if (partner == null) {
            return;
        }
        Vec3 motion = me.getDeltaMovement();
        Vec3 apart = partner.position().subtract(me.position()).multiply(1, 0, 1);
        double distance = Math.max(0.01, apart.length());
        Vec3 towards = apart.scale(1 / distance);
        long left = duet.spinUntil() - minecraft.level.getGameTime();
        if (left > 0) {
            // Both turn the same way around the point between them, looking at each other.
            double pace = SPIN_SPEED * Math.min(1, Math.min(left / 15.0, (Skating.SPIN_TIME - left) / 15.0 + 0.1));
            Vec3 around = new Vec3(-towards.z, 0, towards.x).scale(pace);
            Vec3 pull = towards.scale(Mth.clamp((distance / 2 - CIRCLE) * 0.5, -0.2, 0.2) + pace * pace / CIRCLE);
            me.setDeltaMovement(around.x + pull.x, motion.y, around.z + pull.z);
            float turn = Mth.wrapDegrees(yaw(towards) - me.getYRot()) * 0.4F;
            me.setYRot(me.getYRot() + turn);
            return;
        }
        double pull = distance > FAR ? Math.min(0.12, (distance - FAR) * 0.14) : distance < NEAR ? (distance - NEAR) * 0.08 : 0;
        // A little of the partner's speed passes through the hands, so the two glide as one.
        Vec3 theirs = new Vec3(partner.getX() - partner.xo, 0, partner.getZ() - partner.zo);
        if (theirs.length() > 1) {
            // Not a glide but a teleport or a lag.
            theirs = Vec3.ZERO;
        }
        Vec3 shared = Skating.isOnIce(me) && theirs != Vec3.ZERO ? theirs.subtract(motion.multiply(1, 0, 1)).scale(0.06) : Vec3.ZERO;
        // Shoulder to shoulder: whoever is ahead waits a little, whoever is behind catches up.
        double facing = Math.toRadians(me.getYRot());
        Vec3 ahead = new Vec3(-Math.sin(facing), 0, Math.cos(facing));
        boolean gliding = motion.horizontalDistance() > 0.08 && theirs.length() > 0.08;
        Vec3 level = gliding ? ahead.scale(Mth.clamp(apart.dot(ahead) * 0.05, -0.05, 0.05)) : Vec3.ZERO;
        me.setDeltaMovement(motion.add(towards.scale(pull)).add(shared).add(level));
    }

    private static float yaw(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    static final class Pose extends AvatarRenderStateModifier {
        @Override
        public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
            if (!(avatar instanceof Player player) || !Skating.wearsSkates(player)) {
                return;
            }
            if (Skating.isOnIce(player)) {
                // Long slow strides instead of running.
                state.walkAnimationPos *= 0.4F;
                state.walkAnimationSpeed *= 0.75F;
            }
            Duet duet = Skating.duet(player);
            Entity partner = duet.isAlone() ? null : player.level().getEntity(duet.partner());
            if (partner == null) {
                return;
            }
            Vec3 towards = partner.getPosition(state.partialTick).subtract(player.getPosition(state.partialTick));
            float side = Mth.wrapDegrees(yaw(towards) - state.bodyRot);
            float angle = side * Mth.DEG_TO_RAD;
            if (duet.spinUntil() > player.level().getGameTime()) {
                state.setRenderData(HANDS, new Hands(angle + 0.25F, angle - 0.25F, 1.45F));
            } else {
                state.setRenderData(HANDS, side >= 0 ? new Hands(angle, Float.NaN, 0.95F) : new Hands(Float.NaN, angle, 0.95F));
            }
        }
    }
}
