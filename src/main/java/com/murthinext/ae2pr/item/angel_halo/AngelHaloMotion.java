package com.murthinext.ae2pr.item.angel_halo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.registry.ModItems;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AngelHaloMotion {
    private static final double RETENTION = 0.45;
    private static final double MAX_DRIFT = 0.032;
    private static final float MAX_YAW = 4.5F;
    private static final float MAX_PITCH = 3.0F;
    private static final Map<AbstractClientPlayer, Follow> FOLLOWERS = new WeakHashMap<>();

    private AngelHaloMotion() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof AbstractClientPlayer player)) {
            return;
        }
        if (isWorn(player)) {
            FOLLOWERS.computeIfAbsent(player, ignored -> new Follow()).tick(player);
        } else {
            FOLLOWERS.remove(player);
        }
    }

    public static void apply(
            AbstractClientPlayer player, ModelPart head, PoseStack poses, float partialTick, float relativeHeadYaw) {
        Follow follow = FOLLOWERS.get(player);
        if (follow == null || !isWorn(player)) {
            return;
        }
        Offset lag = follow.previous.lerp(follow.current, partialTick);
        float bodyYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot) - relativeHeadYaw;
        Vec3 local = lag.drift.yRot(bodyYaw * Mth.DEG_TO_RAD);
        poses.translate(local.x, -local.y, -local.z);

        // 绕实际头部枢轴追加缓动，保留潜行等姿势对头部的变换。
        Quaternionf actual = new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot);
        Quaternionf delayed = new Quaternionf()
                .rotationZYX(head.zRot, head.yRot + lag.yaw * Mth.DEG_TO_RAD, head.xRot + lag.pitch * Mth.DEG_TO_RAD);
        poses.rotateAround(delayed.mul(actual.conjugate()), head.x / 16, head.y / 16, head.z / 16);
    }

    private static boolean isWorn(AbstractClientPlayer player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ANGEL_HALO.get());
    }

    private record Offset(Vec3 drift, float yaw, float pitch) {
        private static final Offset REST = new Offset(Vec3.ZERO, 0, 0);

        private Offset lerp(Offset next, float t) {
            return new Offset(drift.lerp(next.drift, t), Mth.lerp(t, yaw, next.yaw), Mth.lerp(t, pitch, next.pitch));
        }
    }

    private static final class Follow {
        private Vec3 lastAnchor;
        private float lastYaw;
        private float lastPitch;
        private int lastTick;
        private Offset previous = Offset.REST;
        private Offset current = Offset.REST;

        private void tick(AbstractClientPlayer player) {
            Vec3 anchor = player.getEyePosition();
            float yaw = player.yHeadRot;
            float pitch = player.getXRot();
            if (lastAnchor == null || player.tickCount != lastTick + 1 || lastAnchor.distanceToSqr(anchor) > 4) {
                previous = current = Offset.REST;
            } else {
                previous = current;
                Vec3 drift = lastAnchor.subtract(anchor).add(previous.drift).scale(RETENTION);
                if (drift.lengthSqr() > MAX_DRIFT * MAX_DRIFT) {
                    drift = drift.normalize().scale(MAX_DRIFT);
                }
                current = new Offset(
                        drift,
                        damp(previous.yaw - Mth.wrapDegrees(yaw - lastYaw), MAX_YAW),
                        damp(previous.pitch - (pitch - lastPitch), MAX_PITCH));
            }
            lastAnchor = anchor;
            lastYaw = yaw;
            lastPitch = pitch;
            lastTick = player.tickCount;
        }

        private static float damp(float delta, float limit) {
            return Mth.clamp((float) (delta * RETENTION), -limit, limit);
        }
    }
}
