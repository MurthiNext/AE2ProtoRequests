package com.murthinext.ae2pr.device.quantum_interface;

import appeng.block.AEBaseEntityBlock;
import com.murthinext.ae2pr.api.def.BlockProperties;
import net.minecraft.world.level.material.MapColor;

public class QuantumEntanglementInterfaceBlock
        extends AEBaseEntityBlock<QuantumEntanglementInterfaceBlockEntity> {

    public QuantumEntanglementInterfaceBlock() {
        super(BlockProperties.metal(MapColor.COLOR_PURPLE));
    }
}
