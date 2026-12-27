package dev.wintertale.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wintertale.PartBlock;
import dev.wintertale.SnowmanEntity;
import dev.wintertale.SnowmanEntity.Act;
import dev.wintertale.SnowmanKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Puts a snowman together from body, head and two arms and moves them: rising, hopping, swinging, flinching, melting. */
final class SnowmanRenderer extends EntityRenderer<SnowmanEntity, SnowmanRenderer.State> {
    private static final int HURT_TIME = 8;

    static final class State extends EntityRenderState {
        private SnowmanKind kind = SnowmanKind.PLAIN;
        private Act act = Act.CALM;
        private float actAge;
        private float hurt;
        private float hopPhase;
        private float hopPower;
        private float bodyYaw;
        private float headYaw;
        private float headPitch;
        private final BlockModelRenderState body = new BlockModelRenderState();
        private final BlockModelRenderState head = new BlockModelRenderState();
        private final BlockModelRenderState arm = new BlockModelRenderState();
        private final BlockModelRenderState ball = new BlockModelRenderState();
    }

    private final BlockDisplayContext displayContext = BlockDisplayContext.create();

    SnowmanRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SnowmanEntity snowman, State state, float partialTick) {
        super.extractRenderState(snowman, state, partialTick);
        state.kind = snowman.kind();
        state.act = snowman.act();
        state.actAge = snowman.actAge(partialTick);
        state.hurt = Mth.clamp(1 - snowman.hurtAge(partialTick) / HURT_TIME, 0, 1);
        state.hopPhase = snowman.hopPhase(partialTick);
        state.hopPower = snowman.hopPower();
        state.bodyYaw = Mth.rotLerp(partialTick, snowman.yBodyRotO, snowman.yBodyRot);
        state.headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partialTick, snowman.yHeadRotO, snowman.yHeadRot) - state.bodyYaw), -75, 75);
        state.headPitch = Mth.clamp(snowman.getXRot(partialTick), -40, 40);
        var resolver = Minecraft.getInstance().getBlockModelResolver();
        resolver.update(state.body, PartBlock.of(state.kind, PartBlock.BODY), displayContext);
        resolver.update(state.head, PartBlock.of(state.kind, PartBlock.HEAD), displayContext);
        resolver.update(state.arm, PartBlock.of(state.kind, PartBlock.ARM), displayContext);
        resolver.update(state.ball, PartBlock.of(PartBlock.BALL), displayContext);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        SnowmanKind kind = state.kind;
        float melt = state.act == Act.MELT ? Mth.clamp(state.actAge / SnowmanEntity.MELT_TIME, 0, 1) : 0;
        float rise = state.act == Act.RISE ? smooth(state.actAge / SnowmanEntity.RISE_TIME) : 1;
        float swing = state.act == Act.WIND_UP ? smooth(state.actAge / (kind.windUp * 0.6F)) : 0;
        float lift = state.act == Act.LIFT ? smooth(state.actAge / (SnowmanEntity.LIFT_TIME * 0.5F))
                : state.act == Act.CALL ? smooth(state.actAge / 8) : 0;
        float release = state.act == Act.THROW ? Mth.clamp(state.actAge / SnowmanEntity.THROW_TIME, 0, 1) : 1;
        float idle = Mth.sin(state.ageInTicks * 0.09F);
        float hop = Math.abs(Mth.sin(state.hopPhase)) * state.hopPower;
        float tremble = (swing + lift) * Mth.sin(state.ageInTicks * 2.4F);

        poseStack.pushPose();
        poseStack.translate(0, (rise - 1) * 2.0F * kind.scale + hop * 0.28F * kind.scale, 0);
        // The models look north, an entity with zero yaw looks south.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.bodyYaw));
        poseStack.scale(kind.scale, kind.scale, kind.scale);
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(state.hopPhase) * 7 * state.hopPower + tremble * 0.8F));
        float forward = release < 1 ? 20 * (1 - release) : 0;
        poseStack.mulPose(Axis.XP.rotationDegrees((swing + lift) * 11 + state.hurt * 16 - forward));

        int overlay = state.hurt > 0 ? OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(true)) : OverlayTexture.NO_OVERLAY;
        // Squashed on the ground between the hops, breathing when it stands; a puddle in the end.
        float tall = (1 + idle * 0.012F + (hop - 0.4F * state.hopPower) * 0.12F) * (1 - melt * 0.88F);
        float wide = (2 - Math.max(tall, 0.6F)) * (1 + melt * 0.35F);
        poseStack.pushPose();
        poseStack.scale(wide, tall, wide);
        draw(state.body, state, poseStack, collector, 0, overlay);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0, kind.neckY / 16 * tall + melt * 0.05F, -melt * 0.55F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.headYaw * (1 - melt)));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.headPitch * (1 - melt) - melt * 80));
        poseStack.mulPose(Axis.ZP.rotationDegrees(idle * 2 + melt * 25));
        draw(state.head, state, poseStack, collector, 0, overlay);
        poseStack.popPose();

        for (int side = -1; side <= 1; side += 2) {
            boolean throwing = side == 1;
            float up = Math.max(lift, throwing ? swing : 0);
            float angle = 20 + idle * 4 * side + up * (throwing && lift == 0 ? 185 : 155);
            if (throwing && release < 1) {
                angle = Mth.lerp(smooth(release * 2), 205, 45);
            }
            float spread = Mth.lerp(up, 48 + hop * 25, state.act == Act.CALL ? 35 : 12);
            poseStack.pushPose();
            poseStack.translate(side * kind.shoulderX / 16 * (1 + melt * 0.4F), kind.shoulderY / 16 * tall, 0);
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * Mth.lerp(melt, spread, 88)));
            poseStack.mulPose(Axis.XP.rotationDegrees(angle * (1 - melt)));
            draw(state.arm, state, poseStack, collector, 1, overlay);
            if (throwing && swing > 0) {
                poseStack.translate(0, -0.72F, 0);
                float size = 0.42F * swing / Math.max(1, kind.scale * 0.8F);
                poseStack.scale(size, size, size);
                draw(state.ball, state, poseStack, collector, 0.5F, OverlayTexture.NO_OVERLAY);
            }
            poseStack.popPose();
        }
        if (state.act == Act.LIFT) {
            float size = 0.67F * smooth(state.actAge / SnowmanEntity.LIFT_TIME);
            poseStack.translate(0, 2.45F, 0);
            poseStack.scale(size, size, size);
            draw(state.ball, state, poseStack, collector, 0.5F, OverlayTexture.NO_OVERLAY);
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** Draws a model hung by the point at the given height of its block. */
    private static void draw(BlockModelRenderState model, State state, PoseStack poseStack, SubmitNodeCollector collector, float pivot, int overlay) {
        poseStack.pushPose();
        poseStack.translate(-0.5F, -pivot, -0.5F);
        model.submit(poseStack, collector, state.lightCoords, overlay, state.outlineColor);
        poseStack.popPose();
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
