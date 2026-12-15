package com.murthinext.ae2pr.machine.matter_refining_pool;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MachinePartFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

// 物质精炼池结构定义
final class Structure extends AbstractStructureFacade {

    static final int MIN_CASING_COUNT = 10;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .sliceOrigin(0)
            .origin(1, 2)
            .slice("SSSSS####", "BBCBB####", "BBBBB####", "BBBBB####", "#########", "#########")
            .slice("SBBBS#BBB", "B###B#BBB", "B###B#BBB", "B###B####", "#GGG#####", "#########")
            .slice("SBBBS#BBB", "B###B#BHB", "B#U#B#BUB", "B#U#B##U#", "#GUG###U#", "##UTTTTT#")
            .slice("SBBBS#BBB", "B###B#BBB", "B###B#BBB", "B###B####", "#GGG#####", "#########")
            .slice("SSSSS####", "BBBBB####", "BBBBB####", "BBBBB####", "#########", "#########")
            .where(
                    'C',
                    StructurePredicate.blocks(MatterRefiningPool.definition().block()))
            .where(
                    'S',
                    StructurePredicate.casingWithParts(
                            ModBlocks.ZIRCONIUM_IRON_ALLOY_MACHINE_CASING.get(), MIN_CASING_COUNT))
            .where('B', StructurePredicate.blocks(ModBlocks.ZIRCONIA_CORUNDUM_BRICKS.get()))
            .where('G', StructurePredicate.blocks(ModBlocks.FIREPROOF_CRYSTAL_GLASS.get()))
            .where('H', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .where('U', StructurePredicate.pipe(ModBlocks.STRONTIUM_PIPE_BLOCK.get(), RelativeDirection.UP))
            .where('T', StructurePredicate.pipe(ModBlocks.STRONTIUM_PIPE_BLOCK.get(), RelativeDirection.RIGHT))
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.ZIRCONIUM_IRON);
    }

    static BlockPos corePos(BlockPos controllerPos, Direction facing, boolean mirrorSide, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        Direction right = RelativeDirection.RIGHT.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        return controllerPos.relative(back, 2).relative(right, 5);
    }
}
