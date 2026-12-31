package com.murthinext.ae2pr.block.machine_part;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class AbstractAdvancedHatchBlockEntity<V> extends AbstractHatchBlockEntity<V> {

    protected AbstractAdvancedHatchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
}
