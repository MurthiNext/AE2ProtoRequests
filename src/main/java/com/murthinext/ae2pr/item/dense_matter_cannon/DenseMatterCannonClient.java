package com.murthinext.ae2pr.item.dense_matter_cannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.registry.ModParticles;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ae2pr.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DenseMatterCannonClient {

    private static final float HAND_RECOIL_DURATION = 12.0F;
    private static final float CAMERA_RECOIL_DURATION = 10.0F;

    private static final float MUZZLE_LOCAL_X = 0.0F;
    private static final float MUZZLE_LOCAL_Y = 0.04F;
    private static final float MUZZLE_LOCAL_Z = -1.24F;

    private static final Map<Integer, Vec3> THIRD_PERSON_MUZZLE_POS = new HashMap<>();

    private static float handRecoilElapsed = HAND_RECOIL_DURATION;
    private static float cameraRecoilElapsed = CAMERA_RECOIL_DURATION;
    private static float recoilStrength;
    private static float recoilYawSign = 1.0F;
    private static float pendingPitchKick;

    private DenseMatterCannonClient() {}

    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.DENSE_MATTER_CANNON_FX.get(), ParticleFX.Factory::new);
        event.registerSpriteSet(ModParticles.DENSE_MATTER_CANNON_CHARGE_FX.get(), SingularityConvergeFX.Factory::new);
    }

    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new DenseMatterCannonChargeLayer(playerRenderer));
            }
        }
    }

    public static void reset() {
        THIRD_PERSON_MUZZLE_POS.clear();
        handRecoilElapsed = HAND_RECOIL_DURATION;
        cameraRecoilElapsed = CAMERA_RECOIL_DURATION;
        recoilStrength = 0.0F;
        recoilYawSign = 1.0F;
        pendingPitchKick = 0.0F;
    }

    static void recordThirdPersonMuzzleWorldPos(int entityId, Vec3 worldPos) {
        THIRD_PERSON_MUZZLE_POS.put(entityId, worldPos);
    }

    static IClientItemExtensions createItemExtensions() {
        return new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(
                    LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                if (entityLiving.isUsingItem() && entityLiving.getUsedItemHand() == hand) {
                    return HumanoidModel.ArmPose.CROSSBOW_HOLD;
                }
                return HumanoidModel.ArmPose.ITEM;
            }

            @Override
            public boolean applyForgeHandTransform(
                    PoseStack poseStack,
                    LocalPlayer player,
                    HumanoidArm arm,
                    ItemStack itemInHand,
                    float partialTick,
                    float equipProcess,
                    float swingProcess) {
                applySharedHandTransform(poseStack, player, arm, itemInHand, partialTick, equipProcess);
                return true;
            }
        };
    }

    private static void applySharedHandTransform(
            PoseStack poseStack,
            LocalPlayer player,
            HumanoidArm arm,
            ItemStack itemInHand,
            float partialTick,
            float equipProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        poseStack.translate(side * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);

        if (isUsingThisHand(player, arm, itemInHand)) {
            float charged = getChargedTicks(player, itemInHand, partialTick);
            float totalProgress = Mth.clamp(charged / DenseMatterCannonItem.MAX_CHARGE_TICKS, 0.0F, 1.0F);
            float readyProgress = getReadyProgress(charged);
            float time = player.tickCount + partialTick;
            float jitter = (0.0018F + 0.0075F * totalProgress) * (1.0F + 0.45F * readyProgress);
            float jx = Mth.sin(time * 2.9F) * jitter;
            float jy = Mth.cos(time * 3.7F) * jitter;
            poseStack.translate(jx, jy - 0.02F * totalProgress, 0.08F * totalProgress);
            poseStack.mulPose(Axis.XP.rotationDegrees(2.4F * totalProgress));
        }

        if (handRecoilElapsed < HAND_RECOIL_DURATION) {
            float norm = Mth.clamp((handRecoilElapsed + partialTick) / HAND_RECOIL_DURATION, 0.0F, 1.0F);
            float envelope = recoilCurve(norm) * recoilStrength;
            poseStack.translate(0.0F, 0.042F * envelope, 0.24F * envelope);
            poseStack.mulPose(Axis.XP.rotationDegrees(15.5F * envelope));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-side * 3.2F * envelope));
        }
    }

    private static float recoilCurve(float norm) {
        if (norm < 0.18F) {
            float up = norm / 0.18F;
            return Mth.sin(up * Mth.HALF_PI);
        }
        float down = (norm - 0.18F) / 0.82F;
        return (float) (Math.exp(-4.0D * down) * Math.cos(down * 4.2D));
    }

    static void onChargeTick(LivingEntity entity, int chargedTicks) {
        // 蓄力达到满额（3s）后不再生成汇聚粒子
        if (chargedTicks >= DenseMatterCannonItem.MAX_CHARGE_TICKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean firstPersonLocal = entity == mc.player && mc.options.getCameraType().isFirstPerson();

        Vec3 muzzlePos = firstPersonLocal
                ? computeFirstPersonMuzzleWorldPos(entity)
                : THIRD_PERSON_MUZZLE_POS.getOrDefault(entity.getId(), computeFallbackThirdPersonMuzzlePos(entity));
        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();

        float preProgress = Mth.clamp(chargedTicks / (float) DenseMatterCannonItem.MIN_CHARGE_TICKS, 0.0F, 1.0F);
        float readyProgress = getReadyProgress(chargedTicks);
        RandomSource random = entity.level().getRandom();
        int count = 2 + Math.round(4.0F * preProgress + 2.0F * readyProgress);

        for (int i = 0; i < count; i++) {
            double theta = random.nextDouble() * Math.PI * 2.0D;
            double phi = Math.acos(2.0D * random.nextDouble() - 1.0D);
            // 第三人称大幅收紧粒子汇聚范围
            double radius = firstPersonLocal
                    ? 0.28D + random.nextDouble() * 0.30D
                    : 0.14D + random.nextDouble() * 0.16D;
            double ox = Math.sin(phi) * Math.cos(theta) * radius;
            double oy = Math.cos(phi) * radius;
            double oz = Math.sin(phi) * Math.sin(theta) * radius;

            double px = muzzlePos.x + ox;
            double py = muzzlePos.y + oy;
            double pz = muzzlePos.z + oz;

            if (firstPersonLocal && camPos.distanceToSqr(px, py, pz) < 0.72D) {
                continue;
            }

            Particle particle = mc.particleEngine.createParticle(
                    ModParticles.DENSE_MATTER_CANNON_CHARGE_FX.get(),
                    px,
                    py,
                    pz,
                    -ox * 0.145D,
                    -oy * 0.145D,
                    -oz * 0.145D);
            if (particle != null && !firstPersonLocal) {
                particle.scale(0.42F);
            }
        }
    }

    static void handleShot(DenseMatterCannonShotPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        Vec3 waveStart = new Vec3(packet.x(), packet.y(), packet.z());
        Vec3 waveEnd = waveStart.add(
                packet.dx() * packet.length(), packet.dy() * packet.length(), packet.dz() * packet.length());

        // 若存在发射者实体，将冲击波起点改至真实炮口并沿指向命中点的射线发射
        if (packet.shooterId() >= 0) {
            Entity shooterEntity = mc.level.getEntity(packet.shooterId());
            if (shooterEntity instanceof LivingEntity shooter) {
                boolean firstPersonShooter = shooter == mc.player && mc.options.getCameraType().isFirstPerson();
                waveStart = firstPersonShooter
                        ? computeFirstPersonMuzzleWorldPos(shooter)
                        : THIRD_PERSON_MUZZLE_POS.getOrDefault(
                                shooter.getId(), computeFallbackThirdPersonMuzzlePos(shooter));
            }
        }

        Vec3 delta = waveEnd.subtract(waveStart);
        double totalDist = delta.length();
        Vec3 waveDir = totalDist > 1.0E-4D
                ? delta.scale(1.0D / totalDist)
                : new Vec3(packet.dx(), packet.dy(), packet.dz());
        int steps = Mth.clamp((int) Math.ceil(totalDist), 1, 64);

        float scale = 0.95F + 0.50F * packet.chargeProgress();
        for (int i = 0; i < steps; i++) {
            double dist = 0.35D + i;
            if (dist > totalDist) {
                break;
            }
            mc.particleEngine.createParticle(
                    ModParticles.DENSE_MATTER_CANNON_FX.get(),
                    waveStart.x + waveDir.x * dist,
                    waveStart.y + waveDir.y * dist,
                    waveStart.z + waveDir.z * dist,
                    scale,
                    0.0D,
                    0.0D);
        }

        LocalPlayer localPlayer = mc.player;
        if (localPlayer != null && packet.shooterId() == localPlayer.getId()) {
            recoilStrength = 0.65F + 0.85F * packet.chargeProgress();
            handRecoilElapsed = 0.0F;
            cameraRecoilElapsed = 0.0F;
            recoilYawSign = localPlayer.getRandom().nextBoolean() ? 1.0F : -1.0F;
            pendingPitchKick += 3.2F + 5.8F * packet.chargeProgress();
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
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            pendingPitchKick = 0.0F;
            return;
        }
        float step = Math.min(pendingPitchKick, Math.max(0.45F, pendingPitchKick * 0.42F));
        player.setXRot(Mth.clamp(player.getXRot() - step, -90.0F, 90.0F));
        player.xRotO = Mth.clamp(player.xRotO - step, -90.0F, 90.0F);
        pendingPitchKick -= step;
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (cameraRecoilElapsed >= CAMERA_RECOIL_DURATION) {
            return;
        }
        float norm =
                Mth.clamp((cameraRecoilElapsed + (float) event.getPartialTick()) / CAMERA_RECOIL_DURATION, 0.0F, 1.0F);
        float impulse = recoilCurve(norm) * recoilStrength;
        event.setPitch(event.getPitch() - 3.0F * impulse);
        event.setYaw(event.getYaw() + recoilYawSign * 0.75F * impulse);
        event.setRoll(event.getRoll() + recoilYawSign * 1.9F * impulse);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !player.isUsingItem() || player.getUsedItemHand() != event.getHand()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof DenseMatterCannonItem)) {
            return;
        }

        float partialTick = event.getPartialTick();
        float charged = getChargedTicks(player, stack, partialTick);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        applySharedHandTransform(poseStack, player, arm, stack, partialTick, event.getEquipProgress());
        poseStack.translate(MUZZLE_LOCAL_X, MUZZLE_LOCAL_Y, MUZZLE_LOCAL_Z);
        SingularityOrbRenderer.renderOrb(
                poseStack, event.getMultiBufferSource(), charged, player.tickCount + partialTick, 1.0F);
        poseStack.popPose();
    }

    static float getChargedTicks(LivingEntity entity, ItemStack stack, float partialTick) {
        int remaining = entity.getUseItemRemainingTicks();
        float used = stack.getUseDuration() - remaining + partialTick;
        return Math.max(0.0F, used);
    }

    private static boolean isUsingThisHand(LocalPlayer player, HumanoidArm arm, ItemStack stack) {
        if (!player.isUsingItem() || !(stack.getItem() instanceof DenseMatterCannonItem)) {
            return false;
        }
        HumanoidArm usedArm = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        return usedArm == arm;
    }

    private static float getReadyProgress(float chargedTicks) {
        if (chargedTicks < DenseMatterCannonItem.MIN_CHARGE_TICKS) {
            return 0.0F;
        }
        return Mth.clamp(
                (chargedTicks - DenseMatterCannonItem.MIN_CHARGE_TICKS)
                        / (DenseMatterCannonItem.MAX_CHARGE_TICKS - DenseMatterCannonItem.MIN_CHARGE_TICKS),
                0.0F,
                1.0F);
    }

    private static Vec3 computeFirstPersonMuzzleWorldPos(LivingEntity entity) {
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
            HumanoidArm arm = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                    ? player.getMainArm()
                    : player.getMainArm().getOpposite();
            handSign = arm == HumanoidArm.RIGHT ? 1 : -1;
        }

        // 手持渲染固定使用 70° FOV，按玩家实际世界 FOV 换算屏幕投影，保证粒子严格汇聚到奇点中心
        double handFovTan = Math.tan(Math.toRadians(35.0D));
        double worldFov = mc.options.fov().get();
        double worldFovTan = Math.tan(Math.toRadians(worldFov * 0.5D));

        double handX = handSign * 0.56D;
        double handY = -0.52D + MUZZLE_LOCAL_Y;
        double handDepth = 0.72D - MUZZLE_LOCAL_Z;

        double ndcX = handX / (handDepth * handFovTan);
        double ndcY = handY / (handDepth * handFovTan);

        double worldDepth = 1.45D;
        double worldRight = ndcX * worldDepth * worldFovTan;
        double worldUp = ndcY * worldDepth * worldFovTan;

        return eye.add(look.scale(worldDepth))
                .add(right.scale(worldRight))
                .add(up.scale(worldUp));
    }

    private static Vec3 computeFallbackThirdPersonMuzzlePos(LivingEntity entity) {
        Vec3 eye = entity.getEyePosition(1.0F);
        Vec3 look = entity.getViewVector(1.0F).normalize();
        return eye.add(0.0D, -0.22D, 0.0D).add(look.scale(1.35D));
    }
}
