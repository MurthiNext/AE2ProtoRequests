package com.murthinext.ae2pr.machine.ore_processing_terminal;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;

final class Structure extends AbstractStructureFacade {

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.UP, RelativeDirection.BACK, RelativeDirection.RIGHT)
            .sliceOrigin(1)
            .origin(0, 2)
            .slice(".SSS.", "SSLSS", "SLLLS", "SSLSS", ".SSS.")
            .slice(".SKS.", "S...S", "U.L.U", "S...S", ".SUS.")
            .slice(".GGG.", "G...G", "U.L.U", "G...G", ".GUG.")
            .slice(".SSS.", "SVVVS", "SVLVS", "SVVVS", ".SSS.")
            .where(
                    'K',
                    StructurePredicate.blocks(OreProcessingTerminal.definition().block()))
            .where(
                    'S',
                    StructurePredicate.blocks(ModBlocks.ZIRCONIUM_IRON_ALLOY_MACHINE_CASING.get())
                            .or(StructurePredicate.blocks(ModBlocks.ME_NETWORK_ACCESS_HATCH.get())
                                    .maxCount(1))
                            .or(StructurePredicate.dataLinkHatch()))
            .where('L', StructurePredicate.blocks(ModBlocks.LOGISTICS_CONTROL_CASING.get()))
            .where('G', StructurePredicate.blocks(ModBlocks.CRYSTAL_GLASS.get()))
            .where('V', StructurePredicate.blocks(ModBlocks.CRYSTAL_ASSEMBLY_LINE_GRATING.get()))
            .where('U', StructurePredicate.pipe(ModBlocks.METEOR_STEEL_PIPE_BLOCK.get(), RelativeDirection.UP))
            .where('.', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.ZIRCONIUM_IRON);
    }
}
