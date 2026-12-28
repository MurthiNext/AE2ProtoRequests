package com.murthinext.ae2pr.integration.jei.scene;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.client.render.scene.SceneMeshController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

public final class VirtualWorldRenderer {

    private static final float MIN_ZOOM = 0.35F;
    private static final float BASE_MAX_ZOOM = 4.0F;
    private static final float MAX_DYNAMIC_ZOOM = 32.0F;
    private static final float TARGET_BLOCK_PIXELS = 24.0F;
    private static final float SCENE_FILL_RATIO = 0.88F;
    private static final float FOG_FAR_DISABLED = 1_000_000.0F;

    @Nullable
    private static MultiBufferSource.BufferSource sharedDecorationBuffers;

    @FunctionalInterface
    public interface WorldDecorations {
        void render(PoseStack pose, MultiBufferSource buffers);
    }

    private final VirtualWorld world;
    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final float initialYaw;
    private final float initialPitch;
    private final SceneMeshController meshController = new SceneMeshController();
    private float yaw;
    private float pitch;
    private float zoom = 1.0F;
    private long viewVersion;

    public VirtualWorldRenderer(VirtualWorld world, int x, int y, int width, int height) {
        this(world, x, y, width, height, 135.0F, 25.0F);
    }

    public VirtualWorldRenderer(VirtualWorld world, int x, int y, int width, int height, float yaw, float pitch) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.yaw = yaw;
        this.pitch = pitch;
        this.initialYaw = yaw;
        this.initialPitch = pitch;
    }

    public void rotate(double dragX, double dragY) {
        yaw = (yaw + (float) dragX * 0.7F) % 360.0F;
        pitch = Mth.clamp(pitch + (float) dragY * 0.7F, -89.0F, 89.0F);
        viewVersion++;
    }

    public void zoom(double delta) {
        zoom = Mth.clamp(zoom * (float) Math.pow(1.12, delta), MIN_ZOOM, maxZoom());
        viewVersion++;
    }

    public void reset() {
        yaw = initialYaw;
        pitch = initialPitch;
        zoom = 1.0F;
        viewVersion++;
    }

    public long viewVersion() {
        return viewVersion;
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public Matrix4f transform() {
        AABB bounds = world.bounds();
        double diameter = diameter(bounds);
        float clampedZoom = Mth.clamp(zoom, MIN_ZOOM, maxZoom(diameter));
        zoom = clampedZoom;
        float scale = (float) (Math.min(width, height) * SCENE_FILL_RATIO / diameter) * clampedZoom;
        float centerZ = Mth.clamp((float) (diameter * scale * 0.5 + 100.0), 150.0F, 4000.0F);
        Vec3 center = bounds.getCenter();
        return new Matrix4f()
                .translation(x + width / 2.0F, y + height / 2.0F, centerZ)
                .scale(scale, -scale, scale)
                .rotateX(pitch * Mth.DEG_TO_RAD)
                .rotateY(yaw * Mth.DEG_TO_RAD)
                .translate((float) -center.x, (float) -center.y, (float) -center.z);
    }

    public Vector2f project(Vec3 point) {
        Vector3f projected =
                transform().transformPosition(new Vector3f((float) point.x, (float) point.y, (float) point.z));
        return new Vector2f(projected.x, projected.y);
    }

    public Vec3 cameraRight() {
        return cameraAxis(1.0F, 0.0F, 0.0F);
    }

    public Vec3 cameraUp() {
        return cameraAxis(0.0F, 1.0F, 0.0F);
    }

    public Vec3 cameraForward() {
        return cameraAxis(0.0F, 0.0F, 1.0F);
    }

    private Vec3 cameraAxis(float axisX, float axisY, float axisZ) {
        Vector3f axis = new Matrix3f()
                .rotateY(-yaw * Mth.DEG_TO_RAD)
                .rotateX(-pitch * Mth.DEG_TO_RAD)
                .transform(new Vector3f(axisX, axisY, axisZ));
        return new Vec3(axis.x, axis.y, axis.z);
    }

    public void render(GuiGraphics graphics, @Nullable WorldDecorations decorations, @Nullable Runnable overlay) {
        render(graphics, null, decorations, overlay);
    }

    public void render(
            GuiGraphics graphics,
            @Nullable WorldDecorations content,
            @Nullable WorldDecorations decorations,
            @Nullable Runnable overlay) {
        graphics.flush();
        Matrix4f guiTransform = graphics.pose().last().pose();
        Vector3f topLeft = guiTransform.transformPosition(new Vector3f(x, y, 0));
        Vector3f bottomRight = guiTransform.transformPosition(new Vector3f(x + width, y + height, 0));
        graphics.enableScissor(
                Mth.floor(topLeft.x), Mth.floor(topLeft.y), Mth.ceil(bottomRight.x), Mth.ceil(bottomRight.y));

        boolean meshReady =
                meshController.ensureMesh(world.revision(), world.visibleBlockCount(), world::createRenderSnapshot);

        PoseStack pose = graphics.pose();
        float oldFogStart = RenderSystem.getShaderFogStart();
        float oldFogEnd = RenderSystem.getShaderFogEnd();
        float[] oldFogColor = RenderSystem.getShaderFogColor().clone();
        FogShape oldFogShape = RenderSystem.getShaderFogShape();

        try {
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            pose.pushPose();
            try {
                pose.mulPoseMatrix(transform());
                pose.last()
                        .normal()
                        .mul(new Matrix3f()
                                .scaling(1.0F, -1.0F, 1.0F)
                                .rotateX(pitch * Mth.DEG_TO_RAD)
                                .rotateY(yaw * Mth.DEG_TO_RAD));

                Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix())
                        .mul(pose.last().pose());
                Matrix4f projection = RenderSystem.getProjectionMatrix();

                RenderSystem.runAsFancy(() -> {
                    RenderSystem.setShaderFogColor(1.0F, 1.0F, 1.0F, 0.0F);
                    RenderSystem.setShaderFogStart(0.0F);
                    RenderSystem.setShaderFogEnd(FOG_FAR_DISABLED);
                    RenderSystem.setShaderFogShape(FogShape.SPHERE);
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

                    if (meshReady) {
                        meshController.drawOpaque(modelView, projection);
                    }
                    if (content != null) {
                        Lighting.setupFor3DItems();
                        try {
                            MultiBufferSource.BufferSource contentBuffers = decorationBuffers();
                            content.render(pose, contentBuffers);
                            contentBuffers.endBatch();
                        } finally {
                            Lighting.setupForFlatItems();
                        }
                        RenderSystem.enableDepthTest();
                        RenderSystem.depthMask(true);
                        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                    }
                    if (meshReady) {
                        meshController.drawTranslucent(modelView, projection);
                    }
                    if (decorations != null) {
                        MultiBufferSource.BufferSource decorationBuffers = decorationBuffers();
                        decorations.render(pose, decorationBuffers);
                        decorationBuffers.endBatch();
                    }
                });
            } finally {
                pose.popPose();
            }
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            if (overlay != null) {
                overlay.run();
            }
        } finally {
            RenderSystem.setShaderFogColor(oldFogColor[0], oldFogColor[1], oldFogColor[2], oldFogColor[3]);
            RenderSystem.setShaderFogStart(oldFogStart);
            RenderSystem.setShaderFogEnd(oldFogEnd);
            RenderSystem.setShaderFogShape(oldFogShape);
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            graphics.disableScissor();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private float maxZoom() {
        return maxZoom(diameter(world.bounds()));
    }

    // 随结构尺寸动态提高缩放上限，使巨构也能放大看清单个方块
    private float maxZoom(double diameter) {
        double baseScale = Math.min(width, height) * SCENE_FILL_RATIO / diameter;
        float dynamic = (float) (TARGET_BLOCK_PIXELS / Math.max(0.01, baseScale));
        return Mth.clamp(dynamic, BASE_MAX_ZOOM, MAX_DYNAMIC_ZOOM);
    }

    private static double diameter(AABB bounds) {
        double dx = bounds.getXsize();
        double dy = bounds.getYsize();
        double dz = bounds.getZsize();
        return Math.max(1.0, Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    private static MultiBufferSource.BufferSource decorationBuffers() {
        RenderSystem.assertOnRenderThread();
        if (sharedDecorationBuffers == null) {
            sharedDecorationBuffers = MultiBufferSource.immediate(new BufferBuilder(4096));
        }
        return sharedDecorationBuffers;
    }
}
