package com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon;

import appeng.items.tools.powered.MatterCannonItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.client.render.CannonClientUtils;
import com.murthinext.ae2pr.core.config.ServerConfig;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 记录第三人称姿态下物质炮的真实炮口世界坐标，供冲击波起点对齐
@OnlyIn(Dist.CLIENT)
final class MuzzleLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final float MODEL_MUZZLE_X = 0.0F;
    private static final float MODEL_MUZZLE_Y = 0.122F;
    private static final float MODEL_MUZZLE_Z = -0.72F;

    MuzzleLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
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
        if (!ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
            return;
        }
        if (player.getMainHandItem().getItem() instanceof MatterCannonItem) {
            recordHand(poseStack, player, player.getMainArm(), true);
        }
        if (player.getOffhandItem().getItem() instanceof MatterCannonItem) {
            recordHand(poseStack, player, player.getMainArm().getOpposite(), false);
        }
    }

    private void recordHand(PoseStack poseStack, AbstractClientPlayer player, HumanoidArm arm, boolean mainHand) {
        poseStack.pushPose();
        getParentModel().translateToHand(arm, poseStack);
        CannonClientUtils.applyHandBaseTransform(poseStack, arm);
        poseStack.translate(MODEL_MUZZLE_X, MODEL_MUZZLE_Y, MODEL_MUZZLE_Z);

        BetterMatterCannonClient.recordThirdPersonMuzzleWorldPos(
                player.getId(), mainHand, CannonClientUtils.poseOriginToWorld(poseStack));
        poseStack.popPose();
    }
}
