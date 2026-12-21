package com.murthinext.ae2pr.integration.jei.scene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.RenderTypeHelper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

public final class VirtualWorldRenderer {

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
    private final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(new BufferBuilder(262144));
    private final RandomSource random = RandomSource.create();
    private float yaw;
    private float pitch;
    private float zoom = 1.0F;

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
    }

    public void zoom(double delta) {
        zoom = Mth.clamp(zoom * (float) Math.pow(1.12, delta), 0.35F, 4.0F);
    }

    public void reset() {
        yaw = initialYaw;
        pitch = initialPitch;
        zoom = 1.0F;
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public Matrix4f transform() {
        AABB bounds = world.bounds();
        double diameter = Math.sqrt(bounds.getXsize() * bounds.getXsize()
                + bounds.getYsize() * bounds.getYsize()
                + bounds.getZsize() * bounds.getZsize());
        float scale = (float) (Math.min(width, height) * 0.88 / diameter) * zoom;
        Vec3 center = bounds.getCenter();
        return new Matrix4f()
                .translation(x + width / 2.0F, y + height / 2.0F, 150.0F)
                .scale(scale, -scale, scale)
                .rotateX(pitch * Mth.DEG_TO_RAD)
                .rotateY(yaw * Mth.DEG_TO_RAD)
                .translate((float) -center.x, (float) -center.y, (float) -center.z);
    }

    public Vector2f project(Vec3 point) {
        Vector3f projected = transform()
                .transformPosition(new Vector3f((float) point.x, (float) point.y, (float) point.z));
        return new Vector2f(projected.x, projected.y);
    }

    public void render(
            GuiGraphics graphics, @Nullable WorldDecorations decorations, @Nullable Runnable overlay) {
        graphics.flush();
        Matrix4f guiTransform = graphics.pose().last().pose();
        Vector3f topLeft = guiTransform.transformPosition(new Vector3f(x, y, 0));
        Vector3f bottomRight = guiTransform.transformPosition(new Vector3f(x + width, y + height, 0));
        graphics.enableScissor(
                Mth.floor(topLeft.x), Mth.floor(topLeft.y), Mth.ceil(bottomRight.x), Mth.ceil(bottomRight.y));
        PoseStack pose = graphics.pose();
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
                var dispatcher = Minecraft.getInstance().getBlockRenderer();
                for (RenderType layer : RenderType.chunkBufferLayers()) {
                    for (BlockPos pos : world.positions()) {
                        if (!world.isVisible(pos)) {
                            continue;
                        }
                        BlockState state = world.getBlockState(pos);
                        var model = dispatcher.getBlockModel(state);
                        ModelData data = model.getModelData(world, pos, state, ModelData.EMPTY);
                        random.setSeed(state.getSeed(pos));
                        if (!model.getRenderTypes(state, random, data).contains(layer)) {
                            continue;
                        }
                        pose.pushPose();
                        pose.translate(pos.getX(), pos.getY(), pos.getZ());
                        dispatcher.renderBatched(
                                state,
                                pos,
                                world,
                                pose,
                                buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false)),
                                true,
                                random,
                                data,
                                layer);
                        pose.popPose();
                    }
                    buffers.endBatch();
                }
                if (decorations != null) {
                    decorations.render(pose, buffers);
                    buffers.endBatch();
                }
            } finally {
                pose.popPose();
            }
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            if (overlay != null) {
                overlay.run();
            }
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            graphics.disableScissor();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
