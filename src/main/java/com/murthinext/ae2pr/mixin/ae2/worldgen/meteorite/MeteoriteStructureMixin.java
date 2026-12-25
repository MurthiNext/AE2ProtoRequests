package com.murthinext.ae2pr.mixin.ae2.worldgen.meteorite;

import appeng.worldgen.meteorite.MeteoriteStructure;
import com.murthinext.ae2pr.core.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 在启用特殊陨石配置时放大世界生成陨石的半径范围。
 *
 * <ul>
 *     <li>{@code generatePieces}（ModifyConstant {@code 6.0F} / {@code 2.0F}）：将陨石随机半径区间由 {@code 2~8} 调整为 {@code 8~16}。</li>
 * </ul>
 */
@Mixin(value = MeteoriteStructure.class, remap = false)
public abstract class MeteoriteStructureMixin {

    @ModifyConstant(method = "generatePieces", constant = @Constant(floatValue = 6.0F))
    private static float ae2pr$enlargeRadiusRange(float original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? 8.0F : original;
    }

    @ModifyConstant(method = "generatePieces", constant = @Constant(floatValue = 2.0F, ordinal = 0))
    private static float ae2pr$raiseRadiusBase(float original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? 8.0F : original;
    }
}
