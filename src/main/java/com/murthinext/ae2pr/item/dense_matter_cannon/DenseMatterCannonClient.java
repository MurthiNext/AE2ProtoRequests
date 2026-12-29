package com.murthinext.ae2pr.item.dense_matter_cannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.client.render.CannonClientUtils;
import com.murthinext.ae2pr.client.render.CannonRecoilState;
import com.murthinext.ae2pr.core.registry.ModParticles;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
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

    private static final float MUZZLE_LOCAL_X = 0.0F;
    private static final float MUZZLE_LOCAL_Y = 0.04F;
    private static final float MUZZLE_LOCAL_Z = -1.24F;

    private static final Map<Integer, Vec3> THIRD_PERSON_MUZZLE_POS = new HashMap<>();
    private static final CannonRecoilState RECOIL = new CannonRecoilState(14.0F, 12.0F);

    private DenseMatterCannonClient() {}

    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.DENSE_MATTER_CANNON_FX.get(), ParticleFX.Factory::new);
        event.registerSpriteSet(ModParticles.DENSE_MATTER_CANNON_CHARGE_FX.get(), SingularityConvergeFX.Factory::new);
    }

    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        CannonClientUtils.addPlayerLayer(event, DenseMatterCannonChargeLayer::new);
    }

    public static void reset() {
        THIRD_PERSON_MUZZLE_POS.clear();
        RECOIL.reset();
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
        CannonClientUtils.applyFirstPersonBaseTransform(poseStack, arm, equipProcess);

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

        RECOIL.applyHandRecoil(poseStack, arm, partialTick);
    }

    static void onChargeTick(LivingEntity entity, int chargedTicks) {
        // 蓄力达到满额（3s）后不再生成汇聚粒子
        if (chargedTicks >= DenseMatterCannonItem.MAX_CHARGE_TICKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean firstPersonLocal =
                entity == mc.player && mc.options.getCameraType().isFirstPerson();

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
            double radius =
                    firstPersonLocal ? 0.28D + random.nextDouble() * 0.30D : 0.14D + random.nextDouble() * 0.16D;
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

        Vec3 packetStart = new Vec3(packet.x(), packet.y(), packet.z());
        Vec3 fallbackDir = new Vec3(packet.dx(), packet.dy(), packet.dz());
        Vec3 waveEnd = packetStart.add(fallbackDir.scale(packet.length()));
        Vec3 waveStart = CannonClientUtils.resolveShotStart(
                mc.level,
                packet.shooterId(),
                packetStart,
                DenseMatterCannonClient::computeFirstPersonMuzzleWorldPos,
                shooter -> THIRD_PERSON_MUZZLE_POS.getOrDefault(
                        shooter.getId(), computeFallbackThirdPersonMuzzlePos(shooter)));

        float scale = 0.95F + 0.50F * packet.chargeProgress();
        CannonClientUtils.forEachTrailPoint(
                waveStart,
                waveEnd,
                fallbackDir,
                (x, y, z) -> mc.particleEngine.createParticle(
                        ModParticles.DENSE_MATTER_CANNON_FX.get(), x, y, z, scale, 0.0D, 0.0D));

        LocalPlayer localPlayer = mc.player;
        if (localPlayer != null && packet.shooterId() == localPlayer.getId()) {
            RECOIL.trigger(
                    localPlayer, 0.95F + 1.05F * packet.chargeProgress(), 4.5F + 8.0F * packet.chargeProgress(), null);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            RECOIL.tick();
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            RECOIL.applyRenderPitchKick(0.45F, 0.42F);
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        RECOIL.applyCameraAngles(event, 3.8F, 1.0F, 2.4F);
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
        boolean mainHand = !(entity instanceof Player player) || player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        return CannonClientUtils.computeFirstPersonMuzzleWorldPos(
                entity, mainHand, 0.56D, -0.52D + MUZZLE_LOCAL_Y, 0.72D - MUZZLE_LOCAL_Z, 1.45D);
    }

    private static Vec3 computeFallbackThirdPersonMuzzlePos(LivingEntity entity) {
        return CannonClientUtils.computeFallbackThirdPersonMuzzlePos(entity, 1.35D);
    }
}
