package com.murthinext.ae2pr.api.machine.multiblock.port;

import net.minecraft.world.level.block.entity.BlockEntity;

public interface HatchPart extends MachinePart {

    default HatchDescriptor hatchDescriptor() {
        if (this instanceof BlockEntity blockEntity
                && blockEntity.getBlockState().getBlock() instanceof HatchBlock hatchBlock) {
            return hatchBlock.descriptor();
        }
        return HatchDescriptor.DEFAULT;
    }

    default HatchKind hatchKind() {
        return hatchDescriptor().kind();
    }

    default HatchSharePolicy sharePolicy() {
        return hatchDescriptor().sharePolicy();
    }
}
