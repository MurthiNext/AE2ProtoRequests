package com.murthinext.ae2pr.effect.screen_corruption;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

final class ScreenCorruptionMask implements AutoCloseable {
    private static final int POLYGON_SIDES = 12;
    private static final float OUTER_BAND_SCALE = 1.78F;
    private static final int CORE_EDGE_VALUE = 204;

    private TextureTarget target;
    private List<ScreenCorruptionState.Region> regions = List.of();
    private boolean animating;

    int update(GuiGraphics graphics, List<ScreenCorruptionState.Region> regions, int width, int height, double time) {
        boolean resized = target == null || target.width != width || target.height != height;
        if (!resized && !animating && this.regions.equals(regions)) {
            return target.getColorTextureId();
        }

        int framebuffer = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        boolean blendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        float[] color = RenderSystem.getShaderColor().clone();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            java.nio.IntBuffer viewport = stack.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            try {
                if (resized) {
                    if (target != null) {
                        target.destroyBuffers();
                    }
                    target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
                    target.setFilterMode(GL11.GL_LINEAR);
                    target.setClearColor(0, 0, 0, 0);
                }
                RenderSystem.disableDepthTest();
                RenderSystem.disableCull();
                RenderSystem.enableBlend();
                RenderSystem.blendEquation(GL14.GL_MAX);
                RenderSystem.setShaderColor(1, 1, 1, 1);
                target.clear(Minecraft.ON_OSX);
                target.bindWrite(true);
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                Matrix4f matrix = graphics.pose().last().pose();
                BufferBuilder buffer = Tesselator.getInstance().getBuilder();
                buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
                animating = false;
                for (ScreenCorruptionState.Region region : regions) {
                    animating |= region.isAnimating(time);
                    double scale = region.scale(time);
                    if (scale <= 0.001) {
                        continue;
                    }
                    int integrity = (int) Math.round((1.0 - region.recoverProgress(time)) * 255.0);
                    appendShatteredRegion(
                            buffer, matrix, region, width, height, (float) scale, MathUtils.clamp(integrity, 0, 255));
                }
                BufferUploader.drawWithShader(buffer.end());
                this.regions = List.copyOf(regions);
            } finally {
                RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
                if (!blendEnabled) {
                    RenderSystem.disableBlend();
                }
                if (cullEnabled) {
                    RenderSystem.enableCull();
                }
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
                RenderSystem.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
                RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            }
        }
        return target.getColorTextureId();
    }

    private static void appendShatteredRegion(
            BufferBuilder buffer,
            Matrix4f matrix,
            ScreenCorruptionState.Region region,
            int screenWidth,
            int screenHeight,
            float scale,
            int integrity) {
        float halfWidth = (float) (region.width() * screenWidth * scale * 0.5);
        float halfHeight = (float) (region.height() * screenHeight * scale * 0.5);
        float centerX = (float) ((region.x() + region.width() * 0.5) * screenWidth);
        float centerY = (float) ((region.y() + region.height() * 0.5) * screenHeight);

        float[] innerX = new float[POLYGON_SIDES];
        float[] innerY = new float[POLYGON_SIDES];
        float[] outerX = new float[POLYGON_SIDES];
        float[] outerY = new float[POLYGON_SIDES];

        float baseAngle = hash(region.seed(), 0) * (float) (Math.PI * 2.0);
        for (int i = 0; i < POLYGON_SIDES; i++) {
            float angleStep = (float) (Math.PI * 2.0 / POLYGON_SIDES);
            float angleJitter = (hash(region.seed(), i * 3 + 1) - 0.5F) * angleStep * 0.45F;
            float angle = baseAngle + i * angleStep + angleJitter;

            // 交替拉出尖角与凹口
            float spike = (i % 3 == 0) ? 1.18F : 0.72F;
            float radius = spike + hash(region.seed(), i * 3 + 2) * 0.34F;
            float outerRadius = radius * OUTER_BAND_SCALE + hash(region.seed(), i * 3 + 3) * 0.14F;

            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            innerX[i] = centerX + cos * halfWidth * radius;
            innerY[i] = centerY + sin * halfHeight * radius;
            outerX[i] = centerX + cos * halfWidth * outerRadius;
            outerY[i] = centerY + sin * halfHeight * outerRadius;
        }

        for (int i = 0; i < POLYGON_SIDES; i++) {
            int next = (i + 1) % POLYGON_SIDES;
            putVertex(buffer, matrix, centerX, centerY, 255, integrity);
            putVertex(buffer, matrix, innerX[i], innerY[i], CORE_EDGE_VALUE, integrity);
            putVertex(buffer, matrix, innerX[next], innerY[next], CORE_EDGE_VALUE, integrity);

            putVertex(buffer, matrix, innerX[i], innerY[i], CORE_EDGE_VALUE, integrity);
            putVertex(buffer, matrix, outerX[i], outerY[i], 0, integrity);
            putVertex(buffer, matrix, outerX[next], outerY[next], 0, integrity);

            putVertex(buffer, matrix, innerX[i], innerY[i], CORE_EDGE_VALUE, integrity);
            putVertex(buffer, matrix, outerX[next], outerY[next], 0, integrity);
            putVertex(buffer, matrix, innerX[next], innerY[next], CORE_EDGE_VALUE, integrity);
        }
    }

    private static void putVertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int value, int integrity) {
        buffer.vertex(matrix, x, y, 0).color(value, integrity, 0, 255).endVertex();
    }

    private static float hash(float seed, int salt) {
        double value = Math.sin(seed * 12.9898 + salt * 78.233) * 43758.5453;
        return (float) (value - Math.floor(value));
    }

    @Override
    public void close() {
        if (target != null) {
            int framebuffer = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            target.destroyBuffers();
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
            target = null;
        }
        regions = List.of();
        animating = false;
    }
}
