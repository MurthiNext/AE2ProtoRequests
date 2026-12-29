package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

// GUI 内嵌 3D 视口封装：统一处理裁剪区域、深度缓冲隔离与雾状态还原
@OnlyIn(Dist.CLIENT)
public final class Gui3DViewport {

    private static final float FOG_FAR_DISABLED = 1_000_000.0F;

    private Gui3DViewport() {}

    public static void disableFog() {
        RenderSystem.setShaderFogColor(1.0F, 1.0F, 1.0F, 0.0F);
        RenderSystem.setShaderFogStart(0.0F);
        RenderSystem.setShaderFogEnd(FOG_FAR_DISABLED);
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
    }

    public static void applyInvertedNormal(PoseStack pose, float pitchDeg, float yawDeg) {
        Matrix3f normal = new Matrix3f().scaling(1.0F, -1.0F, 1.0F).rotateX(pitchDeg * Mth.DEG_TO_RAD);
        if (yawDeg != 0.0F) {
            normal.rotateY(yawDeg * Mth.DEG_TO_RAD);
        }
        pose.last().normal().mul(normal);
    }

    public static void render(
            GuiGraphics graphics,
            int x,
            int y,
            int width,
            int height,
            boolean saveFog,
            Consumer<PoseStack> scene,
            @Nullable Runnable overlay) {
        graphics.flush();
        Matrix4f guiTransform = graphics.pose().last().pose();
        Vector3f topLeft = guiTransform.transformPosition(new Vector3f(x, y, 0.0F));
        Vector3f bottomRight = guiTransform.transformPosition(new Vector3f(x + width, y + height, 0.0F));
        graphics.enableScissor(
                Mth.floor(topLeft.x), Mth.floor(topLeft.y), Mth.ceil(bottomRight.x), Mth.ceil(bottomRight.y));

        PoseStack pose = graphics.pose();
        float oldFogStart = saveFog ? RenderSystem.getShaderFogStart() : 0.0F;
        float oldFogEnd = saveFog ? RenderSystem.getShaderFogEnd() : 0.0F;
        float[] oldFogColor = saveFog ? RenderSystem.getShaderFogColor().clone() : null;
        FogShape oldFogShape = saveFog ? RenderSystem.getShaderFogShape() : null;

        try {
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            pose.pushPose();
            try {
                scene.accept(pose);
            } finally {
                pose.popPose();
            }
            if (overlay != null) {
                RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
                overlay.run();
            }
        } finally {
            if (saveFog) {
                RenderSystem.setShaderFogColor(oldFogColor[0], oldFogColor[1], oldFogColor[2], oldFogColor[3]);
                RenderSystem.setShaderFogStart(oldFogStart);
                RenderSystem.setShaderFogEnd(oldFogEnd);
                RenderSystem.setShaderFogShape(oldFogShape);
            }
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            graphics.disableScissor();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
