package dev.wintertale.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wintertale.SledEntity;
import dev.wintertale.WinterTale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws the sled from an ordinary block model, so it is made by the same generator as everything else. */
final class SledRenderer extends EntityRenderer<SledEntity, SledRenderer.State> {
    static final class State extends EntityRenderState {
        private float yaw;
        private final BlockModelRenderState model = new BlockModelRenderState();
    }

    private final BlockDisplayContext displayContext = BlockDisplayContext.create();

    SledRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.8F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SledEntity sled, State state, float partialTick) {
        super.extractRenderState(sled, state, partialTick);
        state.yaw = sled.getYRot(partialTick);
        Minecraft.getInstance().getBlockModelResolver().update(state.model, WinterTale.SLED_MODEL.get().defaultBlockState(), displayContext);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // The model's front looks north, an entity with zero yaw looks south.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        state.model.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
