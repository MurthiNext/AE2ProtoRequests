package com.murthinext.ae2pr.machine.jig;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class Structure extends AbstractStructureFacade {

    private static final int MIN_CASING_COUNT = 30;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .origin(2, 2)
            .slice("#####", "##S##", "#SKS#", "#SSS#", "S###S", "#####")
            .slice("##S##", "#SSS#", "S###S", "SGGGS", "S###S", "#####")
            .slice("#SSS#", "SSLSS", "S###S", "SGGGS", "S###S", "S###S")
            .slice("##S##", "#SSS#", "S###S", "SGGGS", "S###S", "S###S")
            .slice("#####", "##S##", "#SSS#", "#SSS#", "#SSS#", "#SSS#")
            .where('K', StructurePredicate.blocks(Jig.definition().block()))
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
            .where('G', StructurePredicate.blocks(ModBlocks.CRYSTAL_ASSEMBLY_LINE_GRATING.get()))
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.ZIRCONIUM_IRON);
    }

    static Direction flowDirection(Direction facing, boolean mirrorFront) {
        return RelativeDirection.FRONT.getFacing(facing, Direction.UP, false, mirrorFront);
    }

    static Direction sideDirection(Direction facing, boolean mirrorSide) {
        return RelativeDirection.RIGHT.getFacing(facing, Direction.UP, mirrorSide, false);
    }

    static List<BlockPos> waterCells(
            BlockPos controllerPos, Direction facing, boolean mirrorSide, boolean mirrorFront) {
        Direction back = flowDirection(facing, mirrorFront).getOpposite();
        Direction side = sideDirection(facing, mirrorSide);
        List<BlockPos> cells = new ArrayList<>(12);
        for (int depth = 0; depth <= 3; depth++) {
            for (int offset = -1; offset <= 1; offset++) {
                cells.add(controllerPos
                        .relative(back, depth)
                        .relative(side, offset)
                        .above(2));
            }
        }
        return List.copyOf(cells);
    }
}
