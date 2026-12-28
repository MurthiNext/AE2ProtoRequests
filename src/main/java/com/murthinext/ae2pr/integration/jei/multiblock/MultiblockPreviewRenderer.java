package com.murthinext.ae2pr.integration.jei.multiblock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.integration.jei.scene.VirtualWorldRenderer;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MultiblockPreviewRenderer {

    private static final float RAY_Z_SPAN = 100.0F;
    private static final double EPSILON = 1.0E-6;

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

    public long viewVersion() {
        return renderer.viewVersion();
    }

    @Nullable
    public MultiblockPreview.Cell pick(double mouseX, double mouseY) {
        if (!renderer.contains(mouseX, mouseY) || preview.visibleBlockCount() == 0) {
            return null;
        }
        Matrix4f inverse = renderer.transform().invert();
        Vector3f near = inverse.transformPosition(new Vector3f((float) mouseX, (float) mouseY, RAY_Z_SPAN));
        Vector3f far = inverse.transformPosition(new Vector3f((float) mouseX, (float) mouseY, -RAY_Z_SPAN));
        double dx = far.x - near.x;
        double dy = far.y - near.y;
        double dz = far.z - near.z;
        double lengthSq = dx * dx + dy * dy + dz * dz;
        if (lengthSq < 1.0E-12) {
            return null;
        }
        double invLength = 1.0 / Math.sqrt(lengthSq);
        double dirX = dx * invLength;
        double dirY = dy * invLength;
        double dirZ = dz * invLength;

        // 无限射线与可见包围盒求交，不受缩放倍率与巨构跨度限制
        AABB box = preview.visibleBounds();
        double enterDist = Double.NEGATIVE_INFINITY;
        double exitDist = Double.POSITIVE_INFINITY;

        if (Math.abs(dirX) < 1.0E-12) {
            if (near.x < box.minX || near.x > box.maxX) {
                return null;
            }
        } else {
            double inv = 1.0 / dirX;
            double t1 = (box.minX - near.x) * inv;
            double t2 = (box.maxX - near.x) * inv;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            enterDist = Math.max(enterDist, t1);
            exitDist = Math.min(exitDist, t2);
            if (enterDist > exitDist) {
                return null;
            }
        }

        if (Math.abs(dirY) < 1.0E-12) {
            if (near.y < box.minY || near.y > box.maxY) {
                return null;
            }
        } else {
            double inv = 1.0 / dirY;
            double t1 = (box.minY - near.y) * inv;
            double t2 = (box.maxY - near.y) * inv;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            enterDist = Math.max(enterDist, t1);
            exitDist = Math.min(exitDist, t2);
            if (enterDist > exitDist) {
                return null;
            }
        }

        if (Math.abs(dirZ) < 1.0E-12) {
            if (near.z < box.minZ || near.z > box.maxZ) {
                return null;
            }
        } else {
            double inv = 1.0 / dirZ;
            double t1 = (box.minZ - near.z) * inv;
            double t2 = (box.maxZ - near.z) * inv;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            enterDist = Math.max(enterDist, t1);
            exitDist = Math.min(exitDist, t2);
            if (enterDist > exitDist) {
                return null;
            }
        }

        // 沿裁剪后的包围盒做 3D DDA 体素步进，首中即最近方块
        double startDist = enterDist + EPSILON;
        double startX = near.x + dirX * startDist;
        double startY = near.y + dirY * startDist;
        double startZ = near.z + dirZ * startDist;

        int vx = Mth.floor(startX);
        int vy = Mth.floor(startY);
        int vz = Mth.floor(startZ);
        int stepX = dirX > 0.0 ? 1 : (dirX < 0.0 ? -1 : 0);
        int stepY = dirY > 0.0 ? 1 : (dirY < 0.0 ? -1 : 0);
        int stepZ = dirZ > 0.0 ? 1 : (dirZ < 0.0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dirX) : Double.POSITIVE_INFINITY;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dirY) : Double.POSITIVE_INFINITY;
        double tDeltaZ = stepZ != 0 ? Math.abs(1.0 / dirZ) : Double.POSITIVE_INFINITY;

        double tMaxX =
                stepX > 0 ? (vx + 1.0 - startX) / dirX : (stepX < 0 ? (vx - startX) / dirX : Double.POSITIVE_INFINITY);
        double tMaxY =
                stepY > 0 ? (vy + 1.0 - startY) / dirY : (stepY < 0 ? (vy - startY) / dirY : Double.POSITIVE_INFINITY);
        double tMaxZ =
                stepZ > 0 ? (vz + 1.0 - startZ) / dirZ : (stepZ < 0 ? (vz - startZ) / dirZ : Double.POSITIVE_INFINITY);

        double clipPadding = 1.0E-3;
        Vec3 clipFrom = new Vec3(
                near.x + dirX * (enterDist - clipPadding),
                near.y + dirY * (enterDist - clipPadding),
                near.z + dirZ * (enterDist - clipPadding));
        Vec3 clipTo = new Vec3(
                near.x + dirX * (exitDist + clipPadding),
                near.y + dirY * (exitDist + clipPadding),
                near.z + dirZ * (exitDist + clipPadding));

        int maxSteps = (int) Math.ceil(box.getXsize() + box.getYsize() + box.getZsize()) + 6;
        double maxTravel = exitDist - enterDist + clipPadding;
        double traveled = 0.0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int step = 0; step < maxSteps && traveled <= maxTravel; step++) {
            MultiblockPreview.Cell cell = preview.cellAt(vx, vy, vz);
            if (cell != null && preview.isVisible(vx, vy, vz)) {
                cursor.set(vx, vy, vz);
                BlockState state = preview.getBlockState(vx, vy, vz);
                BlockHitResult hit = state.getShape(preview, cursor).clip(clipFrom, clipTo, cursor);
                if (hit != null) {
                    return cell;
                }
            }
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                traveled = tMaxX;
                vx += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                traveled = tMaxY;
                vy += stepY;
                tMaxY += tDeltaY;
            } else {
                traveled = tMaxZ;
                vz += stepZ;
                tMaxZ += tDeltaZ;
            }
        }
        return null;
    }

    public void render(GuiGraphics graphics, @Nullable BlockPos selected, @Nullable BlockPos hovered) {
        FormedPreviewRenderer formedRenderer =
                preview.showsFormedEffects() ? FormedPreviewRenderer.of(preview.controller()) : null;
        VirtualWorldRenderer.WorldDecorations content = formedRenderer == null
                ? null
                : (pose, buffers) -> formedRenderer.render(
                        new FormedPreviewRenderer.Context(
                                preview,
                                BlockPos.ZERO,
                                Direction.NORTH,
                                preview.repeatSlices(),
                                Util.getMillis() / 50.0,
                                renderer.cameraRight(),
                                renderer.cameraUp(),
                                renderer.cameraForward()),
                        pose,
                        buffers);
        renderer.render(graphics, content, (pose, buffers) -> drawHighlights(pose, buffers, selected, hovered), null);
    }

    private void drawHighlights(
            PoseStack pose, MultiBufferSource buffers, @Nullable BlockPos selected, @Nullable BlockPos hovered) {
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
