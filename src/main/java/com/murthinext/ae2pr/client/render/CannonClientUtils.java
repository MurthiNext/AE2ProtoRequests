package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;
import org.joml.Vector4f;

// 物质炮与致密物质炮共用的第一/第三人称炮口几何与后坐力曲线工具
@OnlyIn(Dist.CLIENT)
public final class CannonClientUtils {

    private static final int MAX_TRAIL_STEPS = 64;

    @FunctionalInterface
    public interface TrailPointConsumer {
        void accept(double x, double y, double z);
    }

    private CannonClientUtils() {}

    public static void addPlayerLayer(
            EntityRenderersEvent.AddLayers event,
            Function<PlayerRenderer, RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> factory) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(factory.apply(playerRenderer));
            }
        }
    }

    public static void applyFirstPersonBaseTransform(PoseStack poseStack, HumanoidArm arm, float equipProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        poseStack.translate(side * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
    }

    public static Vec3 resolveShotStart(
            ClientLevel level,
            int shooterId,
            Vec3 fallbackStart,
            Function<LivingEntity, Vec3> firstPersonMuzzle,
            Function<LivingEntity, Vec3> thirdPersonMuzzle) {
        if (shooterId < 0) {
            return fallbackStart;
        }
        Entity entity = level.getEntity(shooterId);
        if (!(entity instanceof LivingEntity shooter)) {
            return fallbackStart;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = shooter == mc.player && mc.options.getCameraType().isFirstPerson();
        return firstPerson ? firstPersonMuzzle.apply(shooter) : thirdPersonMuzzle.apply(shooter);
    }

    public static void forEachTrailPoint(Vec3 start, Vec3 end, Vec3 fallbackDir, TrailPointConsumer consumer) {
        Vec3 delta = end.subtract(start);
        double totalDist = delta.length();
        Vec3 dir = totalDist > 1.0E-4D ? delta.scale(1.0D / totalDist) : fallbackDir;
        int steps = Mth.clamp((int) Math.ceil(totalDist), 1, MAX_TRAIL_STEPS);
        for (int i = 0; i < steps; i++) {
            double dist = 0.35D + i;
            if (dist > totalDist) {
                break;
            }
            consumer.accept(start.x + dir.x * dist, start.y + dir.y * dist, start.z + dir.z * dist);
        }
    }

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
            HumanoidArm arm =
                    mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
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
