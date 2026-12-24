package com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon;

import appeng.client.render.effects.ParticleTypes;
import appeng.items.tools.powered.MatterCannonItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ae2pr.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BetterMatterCannonClient {

    private static final float HAND_RECOIL_DURATION = 8.0F;
    private static final float CAMERA_RECOIL_DURATION = 7.0F;
    // 低于致密物质炮
    private static final float RECOIL_STRENGTH = 0.40F;
    private static final float PITCH_KICK = 1.6F;

    // 基于 ae2:item/matter_cannon 模型与贴图炮管前端 (-0.5, 0.094, 0) 推算的炮口坐标
    private static final float FP_MUZZLE_HAND_X = 0.393F;
    private static final float FP_MUZZLE_HAND_Y = -0.306F;
    private static final float FP_MUZZLE_HAND_DEPTH = 1.05F;
    private static final double FP_MUZZLE_WORLD_DEPTH = 1.35D;

    private static final Map<Integer, Vec3> THIRD_PERSON_MAIN_MUZZLE = new HashMap<>();
    private static final Map<Integer, Vec3> THIRD_PERSON_OFF_MUZZLE = new HashMap<>();

    private static float handRecoilElapsed = HAND_RECOIL_DURATION;
    private static float cameraRecoilElapsed = CAMERA_RECOIL_DURATION;
    private static float recoilYawSign = 1.0F;
    private static float pendingPitchKick;
    private static HumanoidArm recoilArm = HumanoidArm.RIGHT;

    private BetterMatterCannonClient() {}

    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new MuzzleLayer(playerRenderer));
            }
        }
    }

    public static void reset() {
        THIRD_PERSON_MAIN_MUZZLE.clear();
        THIRD_PERSON_OFF_MUZZLE.clear();
        handRecoilElapsed = HAND_RECOIL_DURATION;
        cameraRecoilElapsed = CAMERA_RECOIL_DURATION;
        recoilYawSign = 1.0F;
        pendingPitchKick = 0.0F;
        recoilArm = HumanoidArm.RIGHT;
    }

    static void recordThirdPersonMuzzleWorldPos(int entityId, boolean mainHand, Vec3 worldPos) {
        (mainHand ? THIRD_PERSON_MAIN_MUZZLE : THIRD_PERSON_OFF_MUZZLE).put(entityId, worldPos);
    }

    static void handleShot(MatterCannonShotPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        Vec3 waveStart = new Vec3(packet.x(), packet.y(), packet.z());
        Vec3 waveEnd = waveStart.add(
                packet.dx() * packet.length(), packet.dy() * packet.length(), packet.dz() * packet.length());

        if (packet.shooterId() >= 0) {
            Entity shooterEntity = mc.level.getEntity(packet.shooterId());
            if (shooterEntity instanceof LivingEntity shooter) {
                boolean firstPersonShooter =
                        shooter == mc.player && mc.options.getCameraType().isFirstPerson();
                waveStart = firstPersonShooter
                        ? computeFirstPersonMuzzleWorldPos(shooter, packet.mainHand())
                        : thirdPersonMuzzlePos(shooter, packet.mainHand());
            }
        }

        Vec3 delta = waveEnd.subtract(waveStart);
        double totalDist = delta.length();
        Vec3 waveDir =
                totalDist > 1.0E-4D ? delta.scale(1.0D / totalDist) : new Vec3(packet.dx(), packet.dy(), packet.dz());
        int steps = Mth.clamp((int) Math.ceil(totalDist), 1, 64);

        for (int i = 0; i < steps; i++) {
            double dist = 0.35D + i;
            if (dist > totalDist) {
                break;
            }
            mc.particleEngine.createParticle(
                    ParticleTypes.MATTER_CANNON,
                    waveStart.x + waveDir.x * dist,
                    waveStart.y + waveDir.y * dist,
                    waveStart.z + waveDir.z * dist,
                    0.0D,
                    0.0D,
                    0.0D);
        }

        LocalPlayer localPlayer = mc.player;
        if (localPlayer != null && packet.shooterId() == localPlayer.getId()) {
            handRecoilElapsed = 0.0F;
            cameraRecoilElapsed = 0.0F;
            recoilYawSign = localPlayer.getRandom().nextBoolean() ? 1.0F : -1.0F;
            recoilArm = packet.mainHand()
                    ? localPlayer.getMainArm()
                    : localPlayer.getMainArm().getOpposite();
            pendingPitchKick += PITCH_KICK;
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (handRecoilElapsed < HAND_RECOIL_DURATION) {
            handRecoilElapsed = Math.min(HAND_RECOIL_DURATION, handRecoilElapsed + 1.0F);
        }
        if (cameraRecoilElapsed < CAMERA_RECOIL_DURATION) {
            cameraRecoilElapsed = Math.min(CAMERA_RECOIL_DURATION, cameraRecoilElapsed + 1.0F);
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || pendingPitchKick <= 0.01F) {
            return;
        }
        if (!ServerConfig.CHANGE.enableBetterMatterCannon.get()) {
            pendingPitchKick = 0.0F;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            pendingPitchKick = 0.0F;
            return;
        }
        float step = Math.min(pendingPitchKick, Math.max(0.35F, pendingPitchKick * 0.45F));
        player.setXRot(Mth.clamp(player.getXRot() - step, -90.0F, 90.0F));
        player.xRotO = Mth.clamp(player.xRotO - step, -90.0F, 90.0F);
        pendingPitchKick -= step;
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (cameraRecoilElapsed >= CAMERA_RECOIL_DURATION || !ServerConfig.CHANGE.enableBetterMatterCannon.get()) {
            return;
        }
        float norm =
                Mth.clamp((cameraRecoilElapsed + (float) event.getPartialTick()) / CAMERA_RECOIL_DURATION, 0.0F, 1.0F);
        float impulse = recoilCurve(norm) * RECOIL_STRENGTH;
        event.setPitch(event.getPitch() - 3.0F * impulse);
        event.setYaw(event.getYaw() + recoilYawSign * 0.75F * impulse);
        event.setRoll(event.getRoll() + recoilYawSign * 1.9F * impulse);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (!ServerConfig.CHANGE.enableBetterMatterCannon.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ItemStack stack = event.getItemStack();
        if (player == null || player.isScoping() || !(stack.getItem() instanceof MatterCannonItem)) {
            return;
        }

        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        boolean rightHand = arm == HumanoidArm.RIGHT;
        int side = rightHand ? 1 : -1;

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(side * 0.56F, -0.52F + event.getEquipProgress() * -0.6F, -0.72F);
        if (handRecoilElapsed < HAND_RECOIL_DURATION && arm == recoilArm) {
            float norm = Mth.clamp((handRecoilElapsed + event.getPartialTick()) / HAND_RECOIL_DURATION, 0.0F, 1.0F);
            float envelope = recoilCurve(norm) * RECOIL_STRENGTH;
            poseStack.translate(0.0F, 0.042F * envelope, 0.24F * envelope);
            poseStack.mulPose(Axis.XP.rotationDegrees(15.5F * envelope));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-side * 3.2F * envelope));
        }
        mc.getEntityRenderDispatcher()
                .getItemInHandRenderer()
                .renderItem(
                        player,
                        stack,
                        rightHand
                                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        !rightHand,
                        poseStack,
                        event.getMultiBufferSource(),
                        event.getPackedLight());
        poseStack.popPose();
        event.setCanceled(true);
    }

    private static float recoilCurve(float norm) {
        if (norm < 0.18F) {
            float up = norm / 0.18F;
            return Mth.sin(up * Mth.HALF_PI);
        }
        float down = (norm - 0.18F) / 0.82F;
        return (float) (Math.exp(-4.0D * down) * Math.cos(down * 4.2D));
    }

    private static Vec3 thirdPersonMuzzlePos(LivingEntity shooter, boolean mainHand) {
        Map<Integer, Vec3> cache = mainHand ? THIRD_PERSON_MAIN_MUZZLE : THIRD_PERSON_OFF_MUZZLE;
        return cache.getOrDefault(shooter.getId(), computeFallbackThirdPersonMuzzlePos(shooter));
    }

    private static Vec3 computeFirstPersonMuzzleWorldPos(LivingEntity entity, boolean mainHand) {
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

        // 手持渲染固定使用 70° FOV，按玩家实际世界 FOV 换算屏幕投影，保证冲击波从炮口发出
        double handFovTan = Math.tan(Math.toRadians(35.0D));
        double worldFovTan = Math.tan(Math.toRadians(mc.options.fov().get() * 0.5D));

        double ndcX = (handSign * FP_MUZZLE_HAND_X) / (FP_MUZZLE_HAND_DEPTH * handFovTan);
        double ndcY = FP_MUZZLE_HAND_Y / (FP_MUZZLE_HAND_DEPTH * handFovTan);

        return eye.add(look.scale(FP_MUZZLE_WORLD_DEPTH))
                .add(right.scale(ndcX * FP_MUZZLE_WORLD_DEPTH * worldFovTan))
                .add(up.scale(ndcY * FP_MUZZLE_WORLD_DEPTH * worldFovTan));
    }

    private static Vec3 computeFallbackThirdPersonMuzzlePos(LivingEntity entity) {
        Vec3 eye = entity.getEyePosition(1.0F);
        Vec3 look = entity.getViewVector(1.0F).normalize();
        return eye.add(0.0D, -0.22D, 0.0D).add(look.scale(1.15D));
    }
}
