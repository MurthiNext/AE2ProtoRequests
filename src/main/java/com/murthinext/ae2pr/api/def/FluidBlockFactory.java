package com.murthinext.ae2pr.api.def;

import java.util.function.Supplier;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * 流体方块工厂：需要自定义行为的流体（如附加效果、减速）注册专属的 {@link LiquidBlock} 子类。
 */
@FunctionalInterface
public interface FluidBlockFactory {

    LiquidBlock create(Supplier<? extends FlowingFluid> fluid, BlockBehaviour.Properties properties);
}
