package dev.wintertale.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wintertale.PartBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;

/** An entity that is a single model: a snowball (centred and tumbling) or a snowdrift. */
final class PartRenderer<E extends Entity> extends EntityRenderer<E, PartRenderer.State> {
    static final class State extends EntityRenderState {
        private float spin;
        private float height;
        private final BlockModelRenderState model = new BlockModelRenderState();
    }

    private final BlockDisplayContext displayContext = BlockDisplayContext.create();
    private final int part;
    private final float scale;
    private final boolean ball;

    PartRenderer(EntityRendererProvider.Context context, int part, float scale, boolean ball) {
        super(context);
        this.part = part;
        this.scale = scale;
        this.ball = ball;
        this.shadowRadius = ball ? scale * 0.4F : 0;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(E entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.spin = (entity.tickCount + partialTick) * 18;
        state.height = entity.getBbHeight();
        Minecraft.getInstance().getBlockModelResolver().update(state.model, PartBlock.of(part), displayContext);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        if (ball) {
            poseStack.translate(0, state.height / 2, 0);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.spin * 0.4F));
            poseStack.mulPose(Axis.XP.rotationDegrees(state.spin));
        }
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-0.5F, ball ? -0.5F : 0.0F, -0.5F);
        state.model.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
