package com.murthinext.ae2pr.mixin.guideme;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.integration.guideme.GuidebookSceneBridge;
import guideme.scene.GuidebookLevelRenderer;
import guideme.scene.level.GuidebookLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 接管 GuideME 的 {@link GuidebookLevelRenderer} 静态方块渲染管线，复用与 JEI 共用的静态 VBO 缓存。
 *
 * <ul>
 *     <li>{@code renderContent}（HEAD）：对常规 {@link MultiBufferSource.BufferSource} 改由 {@link GuidebookSceneBridge} 绘制缓存的静态方块网格，并保留方块实体、实体与站点导出器的原有路径。</li>
 * </ul>
 */
@Pseudo
@Mixin(value = GuidebookLevelRenderer.class, remap = false)
public abstract class GuidebookLevelRendererMixin {

    @Shadow(remap = false)
    protected abstract <E extends BlockEntity> void handleBlockEntity(
            PoseStack stack, E blockEntity, MultiBufferSource buffers, float partialTicks);

    @Shadow(remap = false)
    protected abstract void renderEntities(
            GuidebookLevel level, MultiBufferSource.BufferSource buffers, float partialTick);

    @Inject(method = "renderContent", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$renderCachedContent(
            GuidebookLevel level, MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
        if (GuidebookSceneBridge.renderContent(level, buffers, this::handleBlockEntity, this::renderEntities)) {
            ci.cancel();
        }
    }
}
