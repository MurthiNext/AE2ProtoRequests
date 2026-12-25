package com.murthinext.ae2pr.mixin.ae2.debug;

import appeng.debug.MeteoritePlacerItem;
import com.murthinext.ae2pr.core.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 在启用特殊陨石配置时同步放大调试用陨石放置器的生成半径范围。
 *
 * <ul>
 *     <li>{@code onItemUseFirst}（ModifyConstant {@code 6.0F} / {@code 2.0F}）：将随机半径参数由 {@code 2~8} 调整为 {@code 8~16}。</li>
 * </ul>
 */
@Mixin(value = MeteoritePlacerItem.class, remap = false)
public abstract class MeteoritePlacerItemMixin {

    @ModifyConstant(method = "onItemUseFirst", constant = @Constant(floatValue = 6.0F))
    private float ae2pr$enlargeRadiusRange(float original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? 8.0F : original;
    }

    @ModifyConstant(method = "onItemUseFirst", constant = @Constant(floatValue = 2.0F, ordinal = 0))
    private float ae2pr$raiseRadiusBase(float original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? 8.0F : original;
    }
}
