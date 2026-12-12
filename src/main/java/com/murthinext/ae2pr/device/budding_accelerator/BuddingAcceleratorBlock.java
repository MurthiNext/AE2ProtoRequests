package com.murthinext.ae2pr.device.budding_accelerator;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;

public final class BuddingAcceleratorBlock extends AEBaseEntityBlock<BuddingAcceleratorBlockEntity> {

    public BuddingAcceleratorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.facing();
    }
}
