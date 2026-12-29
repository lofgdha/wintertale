package dev.wintertale.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.wintertale.PhotoBlock;
import dev.wintertale.WinterTale;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A painting with the player's photo: the frame takes the proportions of the picture, up to three blocks long. */
final class PhotoRenderer implements BlockEntityRenderer<PhotoBlock.Picture, PhotoRenderer.State> {
    static final class State extends BlockEntityRenderState {
        private float yaw;
        private float halfWidth;
        private float halfHeight;
        private @Nullable Identifier texture;
    }

    private static final Identifier WOOD = Identifier.withDefaultNamespace("textures/block/dark_oak_planks.png");
    private static final Identifier GOLD = Identifier.fromNamespaceAndPath(WinterTale.MODID, "textures/block/gold.png");
    /** Everything is in blocks from the middle of the block; the wall is at z = 0.5. */
    private static final float HALF = 21.5F / 16;
    private static final float FRAME = 2F / 16;
    private static final float WALL = 0.499F;

    PhotoRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotoBlock.Picture picture, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(picture, state, partialTick, camera, crumbling);
        PhotoTextures.Photo photo = PhotoTextures.get(picture.photo());
        state.texture = null;
        if (photo != null) {
            state.texture = photo.at(camera.distanceTo(Vec3.atCenterOf(picture.getBlockPos())));
            state.halfWidth = HALF * Math.min(1, photo.ratio());
            state.halfHeight = HALF * Math.min(1, 1 / photo.ratio());
            state.yaw = picture.facing().toYRot();
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.texture == null) {
            return;
        }
        float w = state.halfWidth;
        float h = state.halfHeight;
        int light = state.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(state.texture), (pose, buffer) ->
                front(pose, buffer, light, -w, -h, w, h, 0.44F, 1, 1));
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(WOOD), (pose, buffer) -> {
            box(pose, buffer, light, -w - FRAME, h, 0.375F, w + FRAME, h + FRAME, 1, 0.125F);
            box(pose, buffer, light, -w - FRAME, -h - FRAME, 0.375F, w + FRAME, -h, 1, 0.125F);
            box(pose, buffer, light, -w - FRAME, -h, 0.375F, -w, h, 0.125F, 1);
            box(pose, buffer, light, w, -h, 0.375F, w + FRAME, h, 0.125F, 1);
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(GOLD), (pose, buffer) -> {
            float r = 1.2F / 16;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    float x = sx * (w + FRAME / 2);
                    float y = sy * (h + FRAME / 2);
                    box(pose, buffer, light, x - r, y - r, 0.356F, x + r, y + r, 0.2F, 0.2F);
                }
            }
        });
        poseStack.popPose();
    }

    /** A rectangle that looks north, away from the wall. */
    private static void front(PoseStack.Pose pose, VertexConsumer buffer, int light, float x0, float y0, float x1, float y1, float z, float u, float v) {
        vertex(pose, buffer, light, x1, y1, z, 0, 0, 0, 0, -1);
        vertex(pose, buffer, light, x1, y0, z, 0, v, 0, 0, -1);
        vertex(pose, buffer, light, x0, y0, z, u, v, 0, 0, -1);
        vertex(pose, buffer, light, x0, y1, z, u, 0, 0, 0, -1);
    }

    /** A box standing out of the wall, without its back. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, int light, float x0, float y0, float z0, float x1, float y1, float u, float v) {
        front(pose, buffer, light, x0, y0, x1, y1, z0, u, v);
        float side = 0.125F;
        vertex(pose, buffer, light, x0, y1, WALL, 0, 0, 0, 1, 0);
        vertex(pose, buffer, light, x1, y1, WALL, u, 0, 0, 1, 0);
        vertex(pose, buffer, light, x1, y1, z0, u, side, 0, 1, 0);
        vertex(pose, buffer, light, x0, y1, z0, 0, side, 0, 1, 0);

        vertex(pose, buffer, light, x0, y0, z0, 0, 0, 0, -1, 0);
        vertex(pose, buffer, light, x1, y0, z0, u, 0, 0, -1, 0);
        vertex(pose, buffer, light, x1, y0, WALL, u, side, 0, -1, 0);
        vertex(pose, buffer, light, x0, y0, WALL, 0, side, 0, -1, 0);

        vertex(pose, buffer, light, x0, y1, z0, side, 0, -1, 0, 0);
        vertex(pose, buffer, light, x0, y0, z0, side, v, -1, 0, 0);
        vertex(pose, buffer, light, x0, y0, WALL, 0, v, -1, 0, 0);
        vertex(pose, buffer, light, x0, y1, WALL, 0, 0, -1, 0, 0);

        vertex(pose, buffer, light, x1, y1, WALL, 0, 0, 1, 0, 0);
        vertex(pose, buffer, light, x1, y0, WALL, 0, v, 1, 0, 0);
        vertex(pose, buffer, light, x1, y0, z0, side, v, 1, 0, 0);
        vertex(pose, buffer, light, x1, y1, z0, side, 0, 1, 0, 0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float x, float y, float z, float u, float v,
            float nx, float ny, float nz) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(PhotoBlock.Picture picture) {
        return new AABB(picture.getBlockPos()).inflate(1.1);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
