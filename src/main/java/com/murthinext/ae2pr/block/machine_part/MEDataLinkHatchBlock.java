package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchDescriptor;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

public final class MEDataLinkHatchBlock extends AbstractHatchBlock {

    private static final HatchDescriptor DESCRIPTOR =
            HatchDescriptor.denied(HatchKind.ADVANCED, "tooltip.ae2pr.me_data_link_hatch");

    public MEDataLinkHatchBlock() {
        super(BlockProperties.metal(MapColor.METAL));
    }

    @Override
    public HatchDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MEDataLinkHatchBlockEntity(pos, state);
    }
}
