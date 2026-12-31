package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.machine.multiblock.port.HatchDescriptor;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class MENetworkAccessHatchBlock extends AbstractAENetworkHatchBlock<MENetworkAccessHatchBlockEntity> {

    private static final HatchDescriptor DESCRIPTOR =
            HatchDescriptor.allowed(HatchKind.ADVANCED, "tooltip.ae2pr.me_network_access_hatch");

    public MENetworkAccessHatchBlock() {
        super(AbstractHatchBlock.defaultProperties());
    }

    @Override
    public HatchDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public void onWrenchRotated(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof MENetworkAccessHatchBlockEntity hatch) {
            hatch.updateGridConnectableSides();
        }
    }
}
