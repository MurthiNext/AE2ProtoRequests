package com.murthinext.ae2pr.machine.matter_phase_transformer;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

final class Structure extends AbstractStructureFacade {

    // 相对于中央反应器底面的两个腔室端面
    static final int EMITTER_Y = 4;
    static final int COLLECTOR_Y = -3;
    private static final int MIN_CASING_COUNT = 26;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .origin(0, 2)
            .slice("##C##", "##B##", "##B##", "##B##", "##G##", "##G##", "##G##", "##B##", "##B##", "##B##", "#####")
            .slice("#BBB#", "##B##", "##G##", "##G##", "##G##", "#GGG#", "##G##", "##G##", "##G##", "##B##", "#BBB#")
            .slice("#BBB#", "BBLBB", "BG#GB", "BG#GB", "GGKGG", "GGKGG", "GGKGG", "BG#GB", "BG#GB", "BBLBB", "#BBB#")
            .slice("#BBB#", "##B##", "##G##", "##G##", "##G##", "#GGG#", "##G##", "##G##", "##G##", "##B##", "#BBB#")
            .slice("#####", "##B##", "##B##", "##B##", "##G##", "##G##", "##G##", "##B##", "##B##", "##B##", "#####")
            .where(
                    'C',
                    StructurePredicate.blocks(
                            MatterPhaseTransformer.definition().block()))
            .where('B', StructurePredicate.casingWith(ModBlocks.ZIRCONIA_CORUNDUM_BRICKS.get(), MIN_CASING_COUNT, ALL))
            .where('G', StructurePredicate.blocks(ModBlocks.FIREPROOF_CRYSTAL_GLASS.get()))
            .where('L', StructurePredicate.blocks(ModBlocks.LOGISTICS_CONTROL_CASING.get()))
            .where('K', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.ZIRCONIA);
    }

    @Override
    protected void onPartCell(Level level, BlockPos pos, boolean formed, boolean active) {
        EnergyCoreBlock.setHidden(level, pos, formed);
    }

    static BlockPos corePos(BlockPos controllerPos, Direction facing, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, false, mirrorFront);
        return controllerPos.relative(back, 2).above(5);
    }
}
