package com.murthinext.ae2pr.mixin.guideme;

import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.integration.guideme.GuidebookSceneBridge;
import guideme.scene.CameraSettings;
import guideme.scene.GuidebookScene;
import guideme.scene.annotation.InWorldAnnotation;
import guideme.scene.level.GuidebookLevel;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 优化 GuideME 的 {@link GuidebookScene} 包围盒与中心点计算，避免大结构场景下的 O(8N) 重复矩阵变换。
 *
 * <ul>
 *     <li>{@code getWorldCenter}（HEAD）：纯方块场景直接基于已缓存的 {@link GuidebookLevel#getBounds()} 以 O(1) 计算中心。</li>
 *     <li>{@code getScreenBounds}（HEAD）：改由 {@link GuidebookSceneBridge#computeScreenBounds(GuidebookScene)} 做无分配线性投影，并按几何版本号与视图矩阵缓存结果。</li>
 * </ul>
 */
@Pseudo
@Mixin(value = GuidebookScene.class, remap = false)
public abstract class GuidebookSceneMixin {

    @Shadow(remap = false)
    @Final
    private GuidebookLevel level;

    @Shadow(remap = false)
    @Final
    private CameraSettings cameraSettings;

    @Shadow(remap = false)
    @Final
    private List<InWorldAnnotation> inWorldAnnotations;

    @Unique
    private long ae2pr$cachedScreenRevision = Long.MIN_VALUE;

    @Unique
    @Nullable
    private Matrix4f ae2pr$cachedScreenMatrix;

    @Unique
    @Nullable
    private Vector4f ae2pr$cachedScreenBounds;

    // 消除原版每格 8 倍重复角循环，纯方块场景直接 O(1) 复用已缓存包围盒
    @Inject(method = "getWorldCenter", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$fastWorldCenter(CallbackInfoReturnable<Vector3fc> cir) {
        if (!ServerConfig.ENABLE_ACCELERATED_GUIDEME.get()
                || level.getEntitiesForRendering().iterator().hasNext()
                || !level.hasFilledBlocks()) {
            return;
        }
        GuidebookLevel.Bounds bounds = level.getBounds();
        cir.setReturnValue(new Vector3f(
                (bounds.min().getX() + bounds.max().getX()) * 0.5F,
                (bounds.min().getY() + bounds.max().getY()) * 0.5F,
                (bounds.min().getZ() + bounds.max().getZ()) * 0.5F));
    }

    @Inject(method = "getScreenBounds", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$fastScreenBounds(CallbackInfoReturnable<Vector4f> cir) {
        if (!ServerConfig.ENABLE_ACCELERATED_GUIDEME.get()
                || !(level instanceof GuidebookSceneBridge.OptimizedLevel optimized)) {
            return;
        }
        boolean cacheable = inWorldAnnotations.isEmpty()
                && !level.getEntitiesForRendering().iterator().hasNext();
        if (cacheable) {
            float oldOffsetX = cameraSettings.getOffsetX();
            float oldOffsetY = cameraSettings.getOffsetY();
            cameraSettings.setOffsetX(0.0F);
            cameraSettings.setOffsetY(0.0F);
            Matrix4f viewMatrix = cameraSettings.getViewMatrix();
            cameraSettings.setOffsetX(oldOffsetX);
            cameraSettings.setOffsetY(oldOffsetY);
            long revision = optimized.ae2pr$geometryRevision();
            if (ae2pr$cachedScreenBounds != null
                    && ae2pr$cachedScreenRevision == revision
                    && viewMatrix.equals(ae2pr$cachedScreenMatrix)) {
                cir.setReturnValue(new Vector4f(ae2pr$cachedScreenBounds));
                return;
            }
            Vector4f computed = GuidebookSceneBridge.computeScreenBounds((GuidebookScene) (Object) this);
            ae2pr$cachedScreenRevision = revision;
            ae2pr$cachedScreenMatrix = new Matrix4f(viewMatrix);
            ae2pr$cachedScreenBounds = new Vector4f(computed);
            cir.setReturnValue(computed);
            return;
        }
        cir.setReturnValue(GuidebookSceneBridge.computeScreenBounds((GuidebookScene) (Object) this));
    }
}
