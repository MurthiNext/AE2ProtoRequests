package com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon;

import appeng.client.render.effects.ParticleTypes;
import appeng.items.tools.powered.MatterCannonItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.client.render.CannonClientUtils;
import com.murthinext.ae2pr.client.render.CannonRecoilState;
import com.murthinext.ae2pr.core.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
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
    private static final CannonRecoilState RECOIL = new CannonRecoilState(8.0F, 7.0F);

    private BetterMatterCannonClient() {}

    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        CannonClientUtils.addPlayerLayer(event, MuzzleLayer::new);
    }

    public static void reset() {
        THIRD_PERSON_MAIN_MUZZLE.clear();
        THIRD_PERSON_OFF_MUZZLE.clear();
        RECOIL.reset();
    }

    static void recordThirdPersonMuzzleWorldPos(int entityId, boolean mainHand, Vec3 worldPos) {
        (mainHand ? THIRD_PERSON_MAIN_MUZZLE : THIRD_PERSON_OFF_MUZZLE).put(entityId, worldPos);
    }

    static void handleShot(MatterCannonShotPacket packet) {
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
                shooter -> computeFirstPersonMuzzleWorldPos(shooter, packet.mainHand()),
                shooter -> thirdPersonMuzzlePos(shooter, packet.mainHand()));

        CannonClientUtils.forEachTrailPoint(
                waveStart,
                waveEnd,
                fallbackDir,
                (x, y, z) -> mc.particleEngine.createParticle(ParticleTypes.MATTER_CANNON, x, y, z, 0.0D, 0.0D, 0.0D));

        LocalPlayer localPlayer = mc.player;
        if (localPlayer != null && packet.shooterId() == localPlayer.getId()) {
            HumanoidArm arm = packet.mainHand()
                    ? localPlayer.getMainArm()
                    : localPlayer.getMainArm().getOpposite();
            RECOIL.trigger(localPlayer, RECOIL_STRENGTH, PITCH_KICK, arm);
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
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        if (!ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
            RECOIL.clearPitchKick();
            return;
        }
        RECOIL.applyRenderPitchKick(0.35F, 0.45F);
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
            return;
        }
        RECOIL.applyCameraAngles(event, 3.0F, 0.75F, 1.9F);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (!ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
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

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        CannonClientUtils.applyFirstPersonBaseTransform(poseStack, arm, event.getEquipProgress());
        RECOIL.applyHandRecoil(poseStack, arm, event.getPartialTick());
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

    private static Vec3 thirdPersonMuzzlePos(LivingEntity shooter, boolean mainHand) {
        Map<Integer, Vec3> cache = mainHand ? THIRD_PERSON_MAIN_MUZZLE : THIRD_PERSON_OFF_MUZZLE;
        return cache.getOrDefault(
                shooter.getId(), CannonClientUtils.computeFallbackThirdPersonMuzzlePos(shooter, 1.15D));
    }

    private static Vec3 computeFirstPersonMuzzleWorldPos(LivingEntity entity, boolean mainHand) {
        return CannonClientUtils.computeFirstPersonMuzzleWorldPos(
                entity, mainHand, FP_MUZZLE_HAND_X, FP_MUZZLE_HAND_Y, FP_MUZZLE_HAND_DEPTH, FP_MUZZLE_WORLD_DEPTH);
    }
}
