package com.murthinext.ae2pr.item.laser_pointer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.client.render.CannonClientUtils;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class LaserPointerMuzzleLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final float THIRD_PERSON_SCALE = 0.65F;
    private static final float THIRD_PERSON_TY = 0.25F / 16.0F;
    private static final float THIRD_PERSON_TZ = -0.75F / 16.0F;
    private static final float MODEL_NOZZLE_Z = -3.75F / 16.0F;

    LaserPointerMuzzleLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            AbstractClientPlayer player,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch) {
        if (LaserPointerItem.isActive(player.getMainHandItem())) {
            recordHand(poseStack, player, player.getMainArm(), true);
        }
        if (LaserPointerItem.isActive(player.getOffhandItem())) {
            recordHand(poseStack, player, player.getMainArm().getOpposite(), false);
        }
    }

    private void recordHand(PoseStack poseStack, AbstractClientPlayer player, HumanoidArm arm, boolean mainHand) {
        poseStack.pushPose();
        getParentModel().translateToHand(arm, poseStack);
        CannonClientUtils.applyHandBaseTransform(poseStack, arm);
        poseStack.translate(0.0F, THIRD_PERSON_TY, THIRD_PERSON_TZ);
        poseStack.scale(THIRD_PERSON_SCALE, THIRD_PERSON_SCALE, THIRD_PERSON_SCALE);
        poseStack.translate(0.0F, 0.0F, MODEL_NOZZLE_Z);

        LaserPointerClient.recordThirdPersonMuzzle(
                player.getId(), mainHand, CannonClientUtils.poseOriginToWorld(poseStack));
        poseStack.popPose();
    }
}
