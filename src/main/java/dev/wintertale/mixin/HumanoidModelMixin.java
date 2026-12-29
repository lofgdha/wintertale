package dev.wintertale.mixin;

import dev.wintertale.client.SkatingClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skaters hold hands: the arm on the partner's side points at them. Applies to armour as well. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void wintertale$holdHands(HumanoidRenderState state, CallbackInfo info) {
        SkatingClient.Hands hands = state.getRenderData(SkatingClient.HANDS);
        if (hands != null) {
            wintertale$point(rightArm, hands.right(), hands.lift());
            wintertale$point(leftArm, hands.left(), hands.lift());
        }
    }

    private static void wintertale$point(ModelPart arm, float angle, float lift) {
        if (!Float.isNaN(angle)) {
            arm.xRot = -lift;
            arm.yRot = angle;
            arm.zRot = 0;
        }
    }
}
