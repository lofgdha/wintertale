package dev.wintertale.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wintertale.PartBlock;
import dev.wintertale.SnowFriend;
import dev.wintertale.SnowFriend.Act;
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

/** Draws the players' snowman from exactly those pieces they have put on it, and moves it once it is alive. */
final class SnowFriendRenderer extends EntityRenderer<SnowFriend, SnowFriendRenderer.State> {
    private static final float SHOULDER_X = 6 / 16F;
    private static final float SHOULDER_Y = 1;
    private static final float NECK = 18 / 16F;

    static final class State extends EntityRenderState {
        private Act act = Act.CALM;
        private float actAge;
        private boolean lively;
        private float bodyYaw;
        private float headYaw;
        private float headPitch;
        private final List<BlockModelRenderState> body = new ArrayList<>();
        private final List<BlockModelRenderState> head = new ArrayList<>();
        private final List<BlockModelRenderState> arms = new ArrayList<>();
        private final BlockModelRenderState ball = new BlockModelRenderState();
    }

    private final BlockDisplayContext displayContext = BlockDisplayContext.create();

    SnowFriendRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    private void add(List<BlockModelRenderState> list, int part) {
        BlockModelRenderState model = new BlockModelRenderState();
        Minecraft.getInstance().getBlockModelResolver().update(model, PartBlock.of(part), displayContext);
        list.add(model);
    }

    @Override
    public void extractRenderState(SnowFriend friend, State state, float partialTick) {
        super.extractRenderState(friend, state, partialTick);
        state.act = friend.act();
        state.actAge = friend.actAge(partialTick);
        state.lively = friend.isLively();
        state.bodyYaw = Mth.rotLerp(partialTick, friend.yBodyRotO, friend.yBodyRot);
        state.headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partialTick, friend.yHeadRotO, friend.yHeadRot) - state.bodyYaw), -75, 75);
        state.headPitch = Mth.clamp(friend.getXRot(partialTick), -30, 30);
        state.body.clear();
        state.head.clear();
        state.arms.clear();
        add(state.body, PartBlock.LOWER);
        add(state.body, PartBlock.MIDDLE);
        if (friend.balls() == 3) {
            add(state.head, PartBlock.BARE_HEAD);
        }
        if (friend.has(SnowFriend.COAL)) {
            add(state.body, PartBlock.BUTTONS);
            add(state.head, PartBlock.FACE);
        }
        if (friend.has(SnowFriend.CARROT)) {
            add(state.head, PartBlock.NOSE);
        }
        if (friend.has(SnowFriend.BUCKET)) {
            add(state.head, PartBlock.HAT);
        }
        if (friend.scarf() != SnowFriend.NO_SCARF) {
            add(state.body, PartBlock.SCARVES + friend.scarf());
        }
        if (friend.has(SnowFriend.STICKS)) {
            add(state.arms, PartBlock.ARM);
        }
        Minecraft.getInstance().getBlockModelResolver().update(state.ball, PartBlock.of(PartBlock.BALL), displayContext);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float idle = state.lively ? Mth.sin(state.ageInTicks * 0.09F) : 0;
        float cheer = state.act == Act.CHEER ? envelope(state.actAge, SnowFriend.CHEER_TIME) : 0;
        float wave = state.act == Act.WAVE ? envelope(state.actAge, SnowFriend.WAVE_TIME) : 0;
        float hop = cheer * Math.abs(Mth.sin(state.actAge * 0.32F));
        float swing = state.act == Act.THROW ? state.actAge / SnowFriend.THROW_TIME : -1;

        poseStack.pushPose();
        poseStack.translate(0, hop * 0.3F, 0);
        // The models look north, an entity with zero yaw looks south.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.bodyYaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees(cheer * Mth.sin(state.actAge * 0.32F) * 8));
        float tall = 1 + idle * 0.012F + (hop - 0.35F * cheer) * 0.1F;
        float wide = 2 - tall;
        poseStack.pushPose();
        poseStack.scale(wide, tall, wide);
        draw(state.body, state, poseStack, collector, 0);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0, NECK * tall, 0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.headYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.headPitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(idle * 2 + wave * 9));
        draw(state.head, state, poseStack, collector, 0);
        poseStack.popPose();

        for (int side = -1; side <= 1; side += 2) {
            float angle = 20 + idle * 4 * side;
            float spread = 48;
            if (side == 1) {
                // A wave of the right hand, high and to the side.
                spread = Mth.lerp(wave, spread, 148 + 18 * Mth.sin(state.actAge * 0.55F));
                angle = Mth.lerp(wave, angle, 0);
                if (swing >= 0) {
                    angle = swing < 0.5F ? Mth.lerp(swing * 2, 20, 205) : Mth.lerp(swing * 2 - 1, 205, 45);
                    spread = 12;
                }
            }
            spread = Mth.lerp(cheer, spread, 140 + 12 * Mth.sin(state.actAge * 0.6F));
            angle = Mth.lerp(cheer, angle, 0);
            poseStack.pushPose();
            poseStack.translate(side * SHOULDER_X, SHOULDER_Y * tall, 0);
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * spread));
            poseStack.mulPose(Axis.XP.rotationDegrees(angle));
            draw(state.arms, state, poseStack, collector, 1);
            if (side == 1 && swing >= 0 && swing < 0.5F) {
                poseStack.translate(0, -0.72F, 0);
                poseStack.scale(0.4F, 0.4F, 0.4F);
                draw(List.of(state.ball), state, poseStack, collector, 0.5F);
            }
            poseStack.popPose();
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** Eases in at the start of an act and out at its end. */
    private static float envelope(float age, float length) {
        return Mth.clamp(Math.min(age, length - age) / 7, 0, 1);
    }

    private static void draw(List<BlockModelRenderState> models, State state, PoseStack poseStack, SubmitNodeCollector collector, float pivot) {
        poseStack.pushPose();
        poseStack.translate(-0.5F, -pivot, -0.5F);
        for (BlockModelRenderState model : models) {
            model.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
        poseStack.popPose();
    }
}
