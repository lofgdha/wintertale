package dev.wintertale.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wintertale.PartBlock;
import dev.wintertale.SnowLump;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;

/** A ball of snow that really rolls. */
final class SnowLumpRenderer extends EntityRenderer<SnowLump, SnowLumpRenderer.State> {
    static final class State extends EntityRenderState {
        private float size;
        private final Quaternionf roll = new Quaternionf();
        private final BlockModelRenderState model = new BlockModelRenderState();
    }

    private final BlockDisplayContext displayContext = BlockDisplayContext.create();

    SnowLumpRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.4F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SnowLump lump, State state, float partialTick) {
        super.extractRenderState(lump, state, partialTick);
        state.size = lump.size();
        lump.rollBefore.slerp(lump.roll, partialTick, state.roll);
        Minecraft.getInstance().getBlockModelResolver().update(state.model, PartBlock.of(PartBlock.BALL), displayContext);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0, state.size / 2, 0);
        poseStack.mulPose(state.roll);
        poseStack.scale(state.size, state.size, state.size);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        state.model.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
