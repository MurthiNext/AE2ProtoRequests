package com.murthinext.ae2pr.machine.crystal_reaction_chamber;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import appeng.core.definitions.AEBlocks;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class Structure extends AbstractStructureFacade {

    private static final int MIN_CASING_COUNT = 19;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .origin(1, 0)
            .slice("S###S", "KBBBS", "SBBBS", "SBBBS", "#SSS#", "#####")
            .slice("#SSS#", "B###B", "B###B", "B###B", "SDDDS", "#BBB#")
            .slice("#SSS#", "B###B", "B#F#B", "B###B", "SEGES", "#BBB#")
            .slice("#SSS#", "B###B", "B###B", "B###B", "SDDDS", "#BBB#")
            .slice("S###S", "SBBBS", "SBBBS", "SBBBS", "#SSS#", "#####")
            .where(
                    'K',
                    StructurePredicate.blocks(
                            CrystalReactionChamber.definition().block()))
            .where(
                    'S',
                    StructurePredicate.casingWith(
                            ModBlocks.CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING.get(), MIN_CASING_COUNT, ALL))
            .where('B', StructurePredicate.blocks(ModBlocks.CRYSTAL_GLASS.get()))
            .where('D', StructurePredicate.blocks(ModBlocks.METEOR_STEEL_BLOCK.get()))
            .where('E', StructurePredicate.blocks(ModBlocks.LOGISTICS_CONTROL_CASING.get()))
            .where('F', StructurePredicate.blocks(AEBlocks.FLAWLESS_BUDDING_QUARTZ.block()))
            .where('G', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.CRYSTAL);
    }

    static BlockPos buddingQuartzPos(
            BlockPos controllerPos, Direction facing, boolean mirrorSide, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        Direction right = RelativeDirection.RIGHT.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        return controllerPos.relative(back, 2).relative(right, 2).above();
    }
}
