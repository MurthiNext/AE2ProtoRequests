package com.murthinext.ae2pr.integration.jei.multiblock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.integration.jei.scene.VirtualWorldRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MultiblockPreviewRenderer {

    private final MultiblockPreview preview;
    private final VirtualWorldRenderer renderer;

    public MultiblockPreviewRenderer(MultiblockPreview preview, int x, int y, int width, int height) {
        this.preview = preview;
        this.renderer = new VirtualWorldRenderer(preview, x, y, width, height);
    }

    public void rotate(double dragX, double dragY) {
        renderer.rotate(dragX, dragY);
    }

    public void zoom(double delta) {
        renderer.zoom(delta);
    }

    public void reset() {
        renderer.reset();
    }

    @Nullable
    public MultiblockPreview.Cell pick(double mouseX, double mouseY) {
        if (!renderer.contains(mouseX, mouseY)) {
            return null;
        }
        Matrix4f inverse = renderer.transform().invert();
        Vector3f near = inverse.transformPosition(new Vector3f((float) mouseX, (float) mouseY, 1000.0F));
        Vector3f far = inverse.transformPosition(new Vector3f((float) mouseX, (float) mouseY, -1000.0F));
        Vec3 from = new Vec3(near.x, near.y, near.z);
        Vec3 to = new Vec3(far.x, far.y, far.z);
        double nearest = Double.MAX_VALUE;
        MultiblockPreview.Cell result = null;
        for (MultiblockPreview.Cell cell : preview.cells()) {
            if (!preview.isVisible(cell.pos())) {
                continue;
            }
            var hit = preview.getBlockState(cell.pos())
                    .getShape(preview, cell.pos())
                    .clip(from, to, cell.pos());
            if (hit != null && hit.getLocation().distanceToSqr(from) < nearest) {
                nearest = hit.getLocation().distanceToSqr(from);
                result = cell;
            }
        }
        return result;
    }

    public void render(GuiGraphics graphics, @Nullable BlockPos selected, @Nullable BlockPos hovered) {
        renderer.render(graphics, (pose, buffers) -> drawHighlights(pose, buffers, selected, hovered), null);
    }

    private void drawHighlights(
            PoseStack pose,
            MultiBufferSource buffers,
            @Nullable BlockPos selected,
            @Nullable BlockPos hovered) {
        if (selected != null && preview.isVisible(selected)) {
            LevelRenderer.renderLineBox(
                    pose,
                    buffers.getBuffer(RenderType.lines()),
                    new AABB(selected).inflate(0.006),
                    0.25F,
                    0.9F,
                    1.0F,
                    1.0F);
        }
        if (hovered != null && !hovered.equals(selected)) {
            LevelRenderer.renderLineBox(
                    pose,
                    buffers.getBuffer(RenderType.lines()),
                    new AABB(hovered).inflate(0.004),
                    1.0F,
                    1.0F,
                    1.0F,
                    0.7F);
        }
    }
}
