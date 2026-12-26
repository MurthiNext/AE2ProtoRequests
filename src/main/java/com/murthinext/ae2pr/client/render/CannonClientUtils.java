package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector3f;
import org.joml.Vector4f;

// 物质炮与致密物质炮共用的第一/第三人称炮口几何与后坐力曲线工具
@OnlyIn(Dist.CLIENT)
public final class CannonClientUtils {

    private CannonClientUtils() {}

    public static float recoilCurve(float norm) {
        if (norm < 0.18F) {
            float up = norm / 0.18F;
            return Mth.sin(up * Mth.HALF_PI);
        }
        float down = (norm - 0.18F) / 0.82F;
        return (float) (Math.exp(-4.0D * down) * Math.cos(down * 4.2D));
    }

    public static Vec3 computeFirstPersonMuzzleWorldPos(
            LivingEntity entity,
            boolean mainHand,
            double handXOffset,
            double handY,
            double handDepth,
            double worldDepth) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = entity.getEyePosition(1.0F);
        Vec3 look = entity.getViewVector(1.0F).normalize();
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (right.lengthSqr() < 1.0E-4D) {
            float yawRad = entity.getViewYRot(1.0F) * Mth.DEG_TO_RAD;
            right = new Vec3(-Mth.cos(yawRad), 0.0D, -Mth.sin(yawRad));
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(look).normalize();
        int handSign = 1;
        if (entity instanceof Player player) {
            HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
            handSign = arm == HumanoidArm.RIGHT ? 1 : -1;
        }

        // 手持渲染固定使用 70° FOV，按玩家实际世界 FOV 换算屏幕投影，保证粒子与冲击波对齐炮口
        double handFovTan = Math.tan(Math.toRadians(35.0D));
        double worldFovTan = Math.tan(Math.toRadians(mc.options.fov().get() * 0.5D));

        double ndcX = (handSign * handXOffset) / (handDepth * handFovTan);
        double ndcY = handY / (handDepth * handFovTan);

        return eye.add(look.scale(worldDepth))
                .add(right.scale(ndcX * worldDepth * worldFovTan))
                .add(up.scale(ndcY * worldDepth * worldFovTan));
    }

    public static Vec3 computeFallbackThirdPersonMuzzlePos(LivingEntity entity, double forwardOffset) {
        Vec3 eye = entity.getEyePosition(1.0F);
        Vec3 look = entity.getViewVector(1.0F).normalize();
        return eye.add(0.0D, -0.22D, 0.0D).add(look.scale(forwardOffset));
    }

    public static void applyHandBaseTransform(PoseStack poseStack, HumanoidArm arm) {
        boolean isLeft = arm == HumanoidArm.LEFT;
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate((isLeft ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
    }

    public static Vec3 poseOriginToWorld(PoseStack poseStack) {
        // poseStack 处于 View 空间 (+X=右/-left, +Y=上/+up, -Z=前/+look)，按相机正交基还原世界坐标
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
        return new Vec3(wx, wy, wz);
    }
}
