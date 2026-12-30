package com.murthinext.ae2pr.item.laser_pointer;

import com.google.common.base.MoreObjects;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.client.render.SharedImmediateBuffers;
import com.murthinext.ae2pr.client.render.BillboardVfx;
import com.murthinext.ae2pr.client.render.CannonClientUtils;
import com.murthinext.ae2pr.mixin.minecraft.accessor.ItemInHandRendererAccessor;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ae2pr.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LaserPointerClient {

    private static final float HAND_BASE_FOV = 70.0F;
    private static final float MODEL_NOZZLE_EMBED_Z = -2.6F / 16.0F;
    private static final float ACTIVE_BASE_X = 0.42F;
    private static final float ACTIVE_BASE_Y = -0.35F;
    private static final float ACTIVE_BASE_Z = -0.76F;
    private static final float IDLE_BASE_X = 0.45F;
    private static final float IDLE_BASE_Y = -0.40F;
    private static final float IDLE_BASE_Z = -0.74F;
    private static final float CONVERGE_DISTANCE = 4.5F;
    private static final float POINTER_FORWARD_OFFSET = -0.10F;

    private static final SharedImmediateBuffers SHARED_BUFFERS = new SharedImmediateBuffers(1024);
    private static final Map<Integer, Vec3> THIRD_PERSON_MAIN_MUZZLE = new HashMap<>();
    private static final Map<Integer, Vec3> THIRD_PERSON_OFF_MUZZLE = new HashMap<>();

    private static final HumanoidModel.ArmPose POINT_POSE =
            HumanoidModel.ArmPose.create("AE2PR_LASER_POINT", false, (model, entity, arm) -> {
                ModelPart targetArm = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
                targetArm.yRot = model.head.yRot + (arm == HumanoidArm.RIGHT ? -0.1F : 0.1F);
                targetArm.xRot = -Mth.HALF_PI + model.head.xRot;
            });

    private LaserPointerClient() {}

    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        CannonClientUtils.addPlayerLayer(event, LaserPointerMuzzleLayer::new);
    }

    public static void reset() {
        THIRD_PERSON_MAIN_MUZZLE.clear();
        THIRD_PERSON_OFF_MUZZLE.clear();
    }

    static void recordThirdPersonMuzzle(int entityId, boolean mainHand, Vec3 worldPos) {
        (mainHand ? THIRD_PERSON_MAIN_MUZZLE : THIRD_PERSON_OFF_MUZZLE).put(entityId, worldPos);
    }

    static IClientItemExtensions createItemExtensions() {
        return new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(
                    LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return LaserPointerItem.isActive(itemStack) ? POINT_POSE : HumanoidModel.ArmPose.ITEM;
            }
        };
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof LaserPointerItem)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isScoping()) {
            return;
        }

        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        boolean active = LaserPointerItem.isActive(stack);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int packedLight = event.getPackedLight();

        poseStack.pushPose();
        applyFirstPersonGripTransform(poseStack, side, active, event.getEquipProgress(), event.getSwingProgress());
        applyCollinearAimRotation(poseStack, side, active);

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, POINTER_FORWARD_OFFSET);
        mc.getEntityRenderDispatcher()
                .getItemInHandRenderer()
                .renderItem(
                        player,
                        stack,
                        ItemDisplayContext.NONE,
                        arm == HumanoidArm.LEFT,
                        poseStack,
                        buffers,
                        packedLight);
        poseStack.popPose();

        if (!player.isInvisible()) {
            renderHoldingArm(mc, player, arm, side, poseStack, buffers, packedLight);
        }

        poseStack.popPose();
        event.setCanceled(true);
    }

    private static void applyFirstPersonGripTransform(
            PoseStack poseStack, int side, boolean active, float equipProgress, float swingProgress) {
        float swingRoot = Mth.sqrt(swingProgress);
        float swingX = -0.25F * Mth.sin(swingRoot * Mth.PI);
        float swingY = 0.16F * Mth.sin(swingRoot * Mth.TWO_PI);
        float swingZ = -0.18F * Mth.sin(swingProgress * Mth.PI);

        float baseX = active ? ACTIVE_BASE_X : IDLE_BASE_X;
        float baseY = active ? ACTIVE_BASE_Y : IDLE_BASE_Y;
        float baseZ = active ? ACTIVE_BASE_Z : IDLE_BASE_Z;
        poseStack.translate(side * (baseX + swingX), baseY + equipProgress * -0.6F + swingY, baseZ + swingZ);
        if (!active) {
            poseStack.mulPose(Axis.XP.rotationDegrees(-8.0F));
        }
        if (swingProgress > 0.0F) {
            float swingPitch = Mth.sin(swingRoot * Mth.PI);
            poseStack.mulPose(Axis.XP.rotationDegrees(swingPitch * -32.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * swingPitch * -12.0F));
        }
    }

    // 使激光笔轴线在透视投影下严格穿过屏幕准星，从而与激光束完全共线
    private static void applyCollinearAimRotation(PoseStack poseStack, int side, boolean active) {
        double px = side * (active ? ACTIVE_BASE_X : IDLE_BASE_X);
        double py = active ? ACTIVE_BASE_Y : IDLE_BASE_Y;
        double pz = active ? ACTIVE_BASE_Z : IDLE_BASE_Z;
        double vx = -px;
        double vy = -py;
        double vz = -CONVERGE_DISTANCE - pz;
        float yawDeg = (float) Math.toDegrees(Math.atan2(-vx, -vz));
        float pitchDeg = (float) Math.toDegrees(Math.atan2(vy, Math.hypot(vx, vz)));
        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
    }

    private static void renderHoldingArm(
            Minecraft mc,
            AbstractClientPlayer player,
            HumanoidArm arm,
            int side,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight) {
        EntityRenderer<? super AbstractClientPlayer> renderer =
                mc.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(side * 0.015F, -0.135F, 0.05F);
        poseStack.mulPose(Axis.YP.rotationDegrees(side * 8.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * 16.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-76.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - side * 20.0F));
        poseStack.translate(side * 0.375F, -0.625F, 0.0F);

        if (arm == HumanoidArm.RIGHT) {
            playerRenderer.renderRightHand(poseStack, buffers, packedLight, player);
        } else {
            playerRenderer.renderLeftHand(poseStack, buffers, packedLight, player);
        }
        poseStack.popPose();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        Matrix4f worldProjection = event.getProjectionMatrix();
        PoseStack poseStack = event.getPoseStack();
        Matrix4f worldViewProj =
                new Matrix4f(worldProjection).mul(poseStack.last().pose());
        float partialTick = event.getPartialTick();
        float time = (mc.level.getGameTime() + partialTick) * 0.35F;

        MultiBufferSource.BufferSource buffers = SHARED_BUFFERS.get();
        VertexConsumer consumer = null;

        for (Player player : mc.level.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            consumer = renderHandBeam(
                    mc,
                    poseStack,
                    buffers,
                    consumer,
                    camera,
                    camPos,
                    worldViewProj,
                    player,
                    InteractionHand.MAIN_HAND,
                    partialTick,
                    time);
            consumer = renderHandBeam(
                    mc,
                    poseStack,
                    buffers,
                    consumer,
                    camera,
                    camPos,
                    worldViewProj,
                    player,
                    InteractionHand.OFF_HAND,
                    partialTick,
                    time);
        }

        if (consumer != null) {
            buffers.endBatch(RenderType.lightning());
        }
    }

    private static VertexConsumer renderHandBeam(
            Minecraft mc,
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            VertexConsumer consumer,
            Camera camera,
            Vec3 camPos,
            Matrix4f worldViewProj,
            Player player,
            InteractionHand hand,
            float partialTick,
            float time) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof LaserPointerItem pointer) || !LaserPointerItem.isActive(stack)) {
            return consumer;
        }

        LaserPointerSpec spec = pointer.spec();
        LaserBeamLogic.BeamTrace trace = LaserBeamLogic.trace(mc.level, player, spec.maxRange(), partialTick);
        Vec3 end = trace.end();
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        boolean firstPersonLocal =
                player == mc.player && mc.options.getCameraType().isFirstPerson();

        Vec3 start = firstPersonLocal && player instanceof LocalPlayer localPlayer
                ? computeFirstPersonMuzzle(mc, camera, worldViewProj, localPlayer, hand, end, partialTick)
                : thirdPersonMuzzle(player, mainHand, partialTick);

        if (start.distanceToSqr(end) < 1.0E-5D) {
            return consumer;
        }

        if (consumer == null) {
            consumer = buffers.getBuffer(RenderType.lightning());
        }

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = poseStack.last().pose();

        float pulse = 0.92F + 0.08F * Mth.sin(time * 2.2F);
        Vec3 direction = end.subtract(start).normalize();
        Vec3 side = BillboardVfx.ribbonSide(camPos, start, direction);

        float glowR = ((spec.glowColor() >> 16) & 0xFF) / 255.0F;
        float glowG = ((spec.glowColor() >> 8) & 0xFF) / 255.0F;
        float glowB = (spec.glowColor() & 0xFF) / 255.0F;
        float coreR = ((spec.coreColor() >> 16) & 0xFF) / 255.0F;
        float coreG = ((spec.coreColor() >> 8) & 0xFF) / 255.0F;
        float coreB = (spec.coreColor() & 0xFF) / 255.0F;

        BillboardVfx.emitColoredRibbon(
                matrix, consumer, start, end, side.scale(spec.glowHalfWidth() * pulse), glowR, glowG, glowB, 0.52F);
        BillboardVfx.emitColoredRibbon(
                matrix, consumer, start, end, side.scale(spec.coreHalfWidth()), coreR, coreG, coreB, 0.95F);

        if (!firstPersonLocal) {
            emitBillboardSpot(matrix, consumer, camera, start, spec.glowHalfWidth() * 1.4F, glowR, glowG, glowB, 0.55F);
            emitBillboardSpot(matrix, consumer, camera, start, spec.coreHalfWidth() * 1.3F, coreR, coreG, coreB, 0.90F);
        }

        if (trace.hitSurface()) {
            Vec3 spotPos = end.subtract(direction.scale(0.015D));
            emitBillboardSpot(matrix, consumer, camera, spotPos, spec.dotRadius() * pulse, glowR, glowG, glowB, 0.65F);
            emitBillboardSpot(matrix, consumer, camera, spotPos, spec.dotRadius() * 0.45F, coreR, coreG, coreB, 0.98F);
        }

        poseStack.popPose();
        return consumer;
    }

    private static void emitBillboardSpot(
            Matrix4f matrix,
            VertexConsumer consumer,
            Camera camera,
            Vec3 center,
            float radius,
            float r,
            float g,
            float b,
            float a) {
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        Vec3 rightVec = new Vec3(-left.x(), -left.y(), -left.z()).scale(radius);
        Vec3 upVec = new Vec3(up.x(), up.y(), up.z()).scale(radius);

        Vec3 pTop = center.add(upVec);
        Vec3 pRight = center.add(rightVec);
        Vec3 pBottom = center.subtract(upVec);
        Vec3 pLeft = center.subtract(rightVec);

        consumer.vertex(matrix, (float) pTop.x, (float) pTop.y, (float) pTop.z)
                .color(r, g, b, a)
                .endVertex();
        consumer.vertex(matrix, (float) pRight.x, (float) pRight.y, (float) pRight.z)
                .color(r, g, b, a)
                .endVertex();
        consumer.vertex(matrix, (float) pBottom.x, (float) pBottom.y, (float) pBottom.z)
                .color(r, g, b, a)
                .endVertex();
        consumer.vertex(matrix, (float) pLeft.x, (float) pLeft.y, (float) pLeft.z)
                .color(r, g, b, a)
                .endVertex();
    }

    // 实时复现当帧手部渲染矩阵链（含晃动、视角旋转缓动与装备高度），消除帧间滞后与 FOV 偏差
    private static Vec3 computeFirstPersonMuzzle(
            Minecraft mc,
            Camera camera,
            Matrix4f worldViewProj,
            LocalPlayer player,
            InteractionHand hand,
            Vec3 end,
            float partialTick) {
        PoseStack handPose = new PoseStack();
        applyBobHurt(handPose, mc, partialTick);
        if (mc.options.bobView().get()) {
            applyBobView(handPose, mc, partialTick);
        }

        float xBob = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float yBob = Mth.lerp(partialTick, player.yBobO, player.yBob);
        handPose.mulPose(Axis.XP.rotationDegrees((player.getViewXRot(partialTick) - xBob) * 0.1F));
        handPose.mulPose(Axis.YP.rotationDegrees((player.getViewYRot(partialTick) - yBob) * 0.1F));

        ItemInHandRendererAccessor accessor =
                (ItemInHandRendererAccessor) mc.getEntityRenderDispatcher().getItemInHandRenderer();
        float equipProgress = hand == InteractionHand.MAIN_HAND
                ? 1.0F - Mth.lerp(partialTick, accessor.ae2pr$getOMainHandHeight(), accessor.ae2pr$getMainHandHeight())
                : 1.0F - Mth.lerp(partialTick, accessor.ae2pr$getOOffHandHeight(), accessor.ae2pr$getOffHandHeight());
        InteractionHand swingingHand = MoreObjects.firstNonNull(player.swingingArm, InteractionHand.MAIN_HAND);
        float swingProgress = swingingHand == hand ? player.getAttackAnim(partialTick) : 0.0F;

        HumanoidArm arm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;

        applyFirstPersonGripTransform(handPose, side, true, equipProgress, swingProgress);
        applyCollinearAimRotation(handPose, side, true);
        handPose.translate(0.0F, 0.0F, POINTER_FORWARD_OFFSET + MODEL_NOZZLE_EMBED_Z);

        Vector3f nozzleView = handPose.last().pose().transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());

        double handFov = HAND_BASE_FOV;
        FogType fog = camera.getFluidInCamera();
        if (fog == FogType.WATER || fog == FogType.LAVA) {
            handFov *= Mth.lerp(mc.options.fovEffectScale().get(), 1.0D, 0.85714287D);
        }
        handFov = ForgeHooksClient.getFieldOfView(mc.gameRenderer, camera, partialTick, handFov, false);

        Matrix4f handProj = mc.gameRenderer.getProjectionMatrix(handFov);
        Vector4f clip = new Vector4f(nozzleView.x(), nozzleView.y(), nozzleView.z(), 1.0F).mul(handProj);
        float ndcX = clip.x() / clip.w();
        float ndcY = clip.y() / clip.w();

        Matrix4f invWorldViewProj = new Matrix4f(worldViewProj).invert();
        Vector4f nearWorld = new Vector4f(ndcX, ndcY, -1.0F, 1.0F).mul(invWorldViewProj);
        nearWorld.div(nearWorld.w());
        Vector4f farWorld = new Vector4f(ndcX, ndcY, 0.5F, 1.0F).mul(invWorldViewProj);
        farWorld.div(farWorld.w());

        Vec3 rayStart = new Vec3(nearWorld.x(), nearWorld.y(), nearWorld.z());
        Vec3 rayDir = new Vec3(farWorld.x() - nearWorld.x(), farWorld.y() - nearWorld.y(), farWorld.z() - nearWorld.z())
                .normalize();
        Vec3 camPos = camera.getPosition();
        double hitDist = camPos.distanceTo(end);
        double depth = Mth.clamp(hitDist * 0.40D, 0.02D, 0.55D);

        return camPos.add(rayStart).add(rayDir.scale(depth));
    }

    private static void applyBobHurt(PoseStack poseStack, Minecraft mc, float partialTick) {
        if (!(mc.getCameraEntity() instanceof LivingEntity living)) {
            return;
        }
        float hurt = living.hurtTime - partialTick;
        if (living.isDeadOrDying()) {
            float death = Math.min(living.deathTime + partialTick, 20.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(40.0F - 8000.0F / (death + 200.0F)));
        }
        if (hurt < 0.0F) {
            return;
        }
        hurt /= living.hurtDuration;
        hurt = Mth.sin(hurt * hurt * hurt * hurt * Mth.PI);
        float dir = living.getHurtDir();
        poseStack.mulPose(Axis.YP.rotationDegrees(-dir));
        float tilt = (float) (-hurt * 14.0D * mc.options.damageTiltStrength().get());
        poseStack.mulPose(Axis.ZP.rotationDegrees(tilt));
        poseStack.mulPose(Axis.YP.rotationDegrees(dir));
    }

    private static void applyBobView(PoseStack poseStack, Minecraft mc, float partialTick) {
        if (!(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        float delta = player.walkDist - player.walkDistO;
        float dist = -(player.walkDist + delta * partialTick);
        float bob = Mth.lerp(partialTick, player.oBob, player.bob);
        poseStack.translate(Mth.sin(dist * Mth.PI) * bob * 0.5F, -Math.abs(Mth.cos(dist * Mth.PI) * bob), 0.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(dist * Mth.PI) * bob * 3.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(Math.abs(Mth.cos(dist * Mth.PI - 0.2F) * bob) * 5.0F));
    }

    private static Vec3 thirdPersonMuzzle(Player player, boolean mainHand, float partialTick) {
        Map<Integer, Vec3> cache = mainHand ? THIRD_PERSON_MAIN_MUZZLE : THIRD_PERSON_OFF_MUZZLE;
        Vec3 cached = cache.get(player.getId());
        if (cached != null) {
            return cached;
        }
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick).normalize();
        return eye.add(0.0D, -0.22D, 0.0D).add(look.scale(0.85D));
    }
}
