package com.murthinext.ae2pr.item.dense_matter_cannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * 挂接在玩家实体渲染器手部骨骼上的第三人称奇点渲染层，与 ItemInHandLayer 使用完全一致的手臂变换链，
 * 确保奇点球在任意姿态、视角与左右手设置下始终精准悬停于炮口正前方。
 */
@OnlyIn(Dist.CLIENT)
final class DenseMatterCannonChargeLayer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final float THIRD_PERSON_SCALE = 0.65F;
    private static final float THIRD_PERSON_TX = 0.0F;
    private static final float THIRD_PERSON_TY = 2.75F / 16.0F;
    private static final float THIRD_PERSON_TZ = -4.25F / 16.0F;
    // 模型炮口前端位于 (0, -0.03125, -0.75)，前推至 -1.12 悬空于炮口正前方
    private static final float MODEL_MUZZLE_X = 0.0F;
    private static final float MODEL_MUZZLE_Y = -0.5F / 16.0F;
    private static final float MODEL_MUZZLE_Z = -1.12F;

    DenseMatterCannonChargeLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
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
        if (!player.isUsingItem()) {
            return;
        }
        ItemStack useItem = player.getUseItem();
        if (!(useItem.getItem() instanceof DenseMatterCannonItem)) {
            return;
        }

        HumanoidArm arm = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        boolean isLeft = arm == HumanoidArm.LEFT;
        float chargedTicks = DenseMatterCannonClient.getChargedTicks(player, useItem, partialTick);

        poseStack.pushPose();
        getParentModel().translateToHand(arm, poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate((isLeft ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
        // 复现 dense_matter_cannon.json 中 thirdperson_righthand / lefthand 显示变换
        poseStack.translate(THIRD_PERSON_TX, THIRD_PERSON_TY, THIRD_PERSON_TZ);
        poseStack.scale(THIRD_PERSON_SCALE, THIRD_PERSON_SCALE, THIRD_PERSON_SCALE);
        poseStack.translate(MODEL_MUZZLE_X, MODEL_MUZZLE_Y, MODEL_MUZZLE_Z);

        // poseStack 处于 View 空间 (+X=右/-left, +Y=上/+up, -Z=前/+look)，按相机正交基精确还原世界坐标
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
        DenseMatterCannonClient.recordThirdPersonMuzzleWorldPos(player.getId(), new Vec3(wx, wy, wz));

        SingularityOrbRenderer.renderOrb(poseStack, bufferSource, chargedTicks, ageInTicks, 1.45F);
        poseStack.popPose();
    }
}
