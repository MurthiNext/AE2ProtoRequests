package com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon;

import appeng.items.tools.powered.MatterCannonItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.core.config.ServerConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector3f;
import org.joml.Vector4f;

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
        if (!ServerConfig.CHANGE.enableBetterMatterCannon.get()) {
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
        boolean isLeft = arm == HumanoidArm.LEFT;
        poseStack.pushPose();
        getParentModel().translateToHand(arm, poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate((isLeft ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
        poseStack.translate(MODEL_MUZZLE_X, MODEL_MUZZLE_Y, MODEL_MUZZLE_Z);

        Vector4f viewPos = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
        viewPos.mul(poseStack.last().pose());
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f look = camera.getLookVector();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        Vec3 camPos = camera.getPosition();
        double wx = camPos.x - left.x() * viewPos.x() + up.x() * viewPos.y() - look.x() * viewPos.z();
        double wy = camPos.y - left.y() * viewPos.x() + up.y() * viewPos.y() - look.y() * viewPos.z();
        double wz = camPos.z - left.z() * viewPos.x() + up.z() * viewPos.y() - look.z() * viewPos.z();
        BetterMatterCannonClient.recordThirdPersonMuzzleWorldPos(player.getId(), mainHand, new Vec3(wx, wy, wz));
        poseStack.popPose();
    }
}
