package com.murthinext.ae2pr.mixin.minecraft.accessor;

import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露第一人称手持渲染器的左右手装备高度插值字段，供激光笔实时计算当帧笔尖位置。
 *
 * <ul>
 *     <li>{@code ae2pr$getMainHandHeight}：读取当前帧主手装备高度。</li>
 *     <li>{@code ae2pr$getOMainHandHeight}：读取上一刻主手装备高度。</li>
 *     <li>{@code ae2pr$getOffHandHeight}：读取当前帧副手装备高度。</li>
 *     <li>{@code ae2pr$getOOffHandHeight}：读取上一刻副手装备高度。</li>
 * </ul>
 */
@Mixin(ItemInHandRenderer.class)
public interface ItemInHandRendererAccessor {

    @Accessor("mainHandHeight")
    float ae2pr$getMainHandHeight();

    @Accessor("oMainHandHeight")
    float ae2pr$getOMainHandHeight();

    @Accessor("offHandHeight")
    float ae2pr$getOffHandHeight();

    @Accessor("oOffHandHeight")
    float ae2pr$getOOffHandHeight();
}
