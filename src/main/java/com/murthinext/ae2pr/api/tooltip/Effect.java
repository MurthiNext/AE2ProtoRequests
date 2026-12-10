package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.tooltip.ColorfulComponent.Segment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

// 单一特效模式的绘制实现，由 ColorfulEffectRenderers 统一调度
@OnlyIn(Dist.CLIENT)
interface Effect {

    int TRANSPARENT_LIGHT = 15728880;

    void render(RenderContext context);

    // 向右额外占用的像素，避免抖动或阴影压到后续文本
    default int rightMargin() {
        return 0;
    }

    record RenderContext(
            Segment segment,
            Font font,
            int x,
            int y,
            int lineX,
            int lineWidth,
            long now,
            Matrix4f pose,
            MultiBufferSource.BufferSource buffers) {}
}
