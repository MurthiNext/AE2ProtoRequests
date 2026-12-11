package com.murthinext.ae2pr.block.fluid;

import java.util.function.Supplier;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * 物质胶水：高黏度且几乎无法行走，水平移动与跳跃都被大幅削弱。
 */
public final class MatterGlueBlock extends LiquidBlock {

    private static final float SPEED_FACTOR = 0.05F;
    private static final float JUMP_FACTOR = 0.1F;

    public MatterGlueBlock(Supplier<? extends FlowingFluid> fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }

    @Override
    public float getSpeedFactor() {
        return SPEED_FACTOR;
    }

    @Override
    public float getJumpFactor() {
        return JUMP_FACTOR;
    }
}
