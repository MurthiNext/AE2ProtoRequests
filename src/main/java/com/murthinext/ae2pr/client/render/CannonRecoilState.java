package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

// 炮类武器共用的客户端手部与相机后坐力状态机
@OnlyIn(Dist.CLIENT)
public final class CannonRecoilState {

    private final float handDuration;
    private final float cameraDuration;
    private float handElapsed;
    private float cameraElapsed;
    private float strength;
    private float yawSign = 1.0F;
    private float pendingPitchKick;

    @Nullable
    private HumanoidArm recoilArm;

    public CannonRecoilState(float handDuration, float cameraDuration) {
        this.handDuration = handDuration;
        this.cameraDuration = cameraDuration;
        this.handElapsed = handDuration;
        this.cameraElapsed = cameraDuration;
    }

    public void trigger(LocalPlayer player, float strength, float pitchKick, @Nullable HumanoidArm targetArm) {
        this.strength = strength;
        this.handElapsed = 0.0F;
        this.cameraElapsed = 0.0F;
        this.yawSign = player.getRandom().nextBoolean() ? 1.0F : -1.0F;
        this.recoilArm = targetArm;
        this.pendingPitchKick += pitchKick;
    }

    public void reset() {
        handElapsed = handDuration;
        cameraElapsed = cameraDuration;
        strength = 0.0F;
        yawSign = 1.0F;
        pendingPitchKick = 0.0F;
        recoilArm = null;
    }

    public void clearPitchKick() {
        pendingPitchKick = 0.0F;
    }

    public void tick() {
        if (handElapsed < handDuration) {
            handElapsed = Math.min(handDuration, handElapsed + 1.0F);
        }
        if (cameraElapsed < cameraDuration) {
            cameraElapsed = Math.min(cameraDuration, cameraElapsed + 1.0F);
        }
    }

    public void applyRenderPitchKick(float minStep, float factor) {
        if (pendingPitchKick <= 0.01F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            pendingPitchKick = 0.0F;
            return;
        }
        float step = Math.min(pendingPitchKick, Math.max(minStep, pendingPitchKick * factor));
        player.setXRot(Mth.clamp(player.getXRot() - step, -90.0F, 90.0F));
        player.xRotO = Mth.clamp(player.xRotO - step, -90.0F, 90.0F);
        pendingPitchKick -= step;
    }

    public void applyCameraAngles(
            ViewportEvent.ComputeCameraAngles event, float pitchScale, float yawScale, float rollScale) {
        if (cameraElapsed >= cameraDuration) {
            return;
        }
        float norm = Mth.clamp((cameraElapsed + (float) event.getPartialTick()) / cameraDuration, 0.0F, 1.0F);
        float impulse = CannonClientUtils.recoilCurve(norm) * strength;
        event.setPitch(event.getPitch() - pitchScale * impulse);
        event.setYaw(event.getYaw() + yawSign * yawScale * impulse);
        event.setRoll(event.getRoll() + yawSign * rollScale * impulse);
    }

    public void applyHandRecoil(PoseStack poseStack, HumanoidArm arm, float partialTick) {
        if (handElapsed >= handDuration) {
            return;
        }
        if (recoilArm != null && recoilArm != arm) {
            return;
        }
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float norm = Mth.clamp((handElapsed + partialTick) / handDuration, 0.0F, 1.0F);
        float envelope = CannonClientUtils.recoilCurve(norm) * strength;
        poseStack.translate(0.0F, 0.042F * envelope, 0.24F * envelope);
        poseStack.mulPose(Axis.XP.rotationDegrees(15.5F * envelope));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-side * 3.2F * envelope));
    }
}
