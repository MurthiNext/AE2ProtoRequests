package com.murthinext.ae2pr.machine.filter_press;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;

final class Structure extends AbstractStructureFacade {

    private static final int MIN_CASING_COUNT = 46;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.LEFT, RelativeDirection.UP, RelativeDirection.BACK)
            .sliceOrigin(1)
            .origin(1, 0)
            .slice("#SSS#", "#SSS#", "#SSS#", "#SSS#")
            .slice("SSSSS", "KSLSS", "SLLLS", "SSSSS")
            .sliceRepeatable(5, 32, "SSSSS", "ASASA", "AAPAA", "AAPAA")
            .slice("SSSSS", "SSLSS", "SLLLS", "SSSSS")
            .slice("#SSS#", "#SSS#", "#SSS#", "#SSS#")
            .where('K', StructurePredicate.blocks(FilterPress.definition().block()))
            .where(
                    'S',
                    StructurePredicate.casingWith(
                            ModBlocks.ZIRCONIUM_IRON_ALLOY_MACHINE_CASING.get(),
                            MIN_CASING_COUNT,
                            MACHINE_PARTS,
                            PATTERN_BUFFER,
                            DATA_LINK,
                            EXTERNAL))
            .where('L', StructurePredicate.blocks(ModBlocks.LOGISTICS_CONTROL_CASING.get()))
            .where(
                    'P',
                    StructurePredicate.blocks(ModBlocks.FILTER_PRESS_PLATE.get())
                            .axis(RelativeDirection.RIGHT))
            .where('A', StructurePredicate.any())
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.ZIRCONIUM_IRON);
    }
}
