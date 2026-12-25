package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.block.feature.ActiveFeatureBlock;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class Structure extends AbstractStructureFacade {

    static final int RADIUS = 6;
    static final int CORE_Y_OFFSET = 5;

    static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.UP, RelativeDirection.BACK, RelativeDirection.RIGHT)
            .sliceOrigin(1)
            .origin(0, 6)
            .slice(
                    "...CCCCCCC...",
                    "..CCCCFCCCC..",
                    ".CFVCCFCCVFC.",
                    "CCVVCCFCCVVCC",
                    "CCCCFFFFFCCCC",
                    "CCCCFCFCFCCCC",
                    "CFFFFFFFFFFFC",
                    "CCCCFCFCFCCCC",
                    "CCCCFFFFFCCCC",
                    "CCVVCCFCCVVCC",
                    ".CFVCCFCCVFC.",
                    "..CCCCFCCCC..",
                    "...CCCCCCC...")
            .slice(
                    "....FCKCF....",
                    "..CC.VFV.CC..",
                    ".CFV.....VFC.",
                    ".CV.......VC.",
                    "F...FVVVF...F",
                    "CV..VCCCV..VC",
                    "CF..VCFCV..FC",
                    "CV..VCCCV..VC",
                    "F...FVVVF...F",
                    ".CV.......VC.",
                    ".CFV.....VFC.",
                    "..CC.VFV.CC..",
                    "....FCCCF....")
            .slice(
                    ".............",
                    "..CV.....VC..",
                    ".CF.......FC.",
                    ".V.........V.",
                    ".............",
                    ".....CVC.....",
                    ".....VFV.....",
                    ".....CVC.....",
                    ".............",
                    ".V.........V.",
                    ".CF.......FC.",
                    "..CV.....VC..",
                    ".............")
            .slice(
                    ".............",
                    "..V.......V..",
                    ".VF.......FV.",
                    ".............",
                    ".............",
                    "......F......",
                    ".....FEF.....",
                    "......F......",
                    ".............",
                    ".............",
                    ".VF.......FV.",
                    "..V.......V..",
                    ".............")
            .slice(
                    ".............",
                    "..C.......C..",
                    ".CF.......FC.",
                    ".............",
                    "....FFFFF....",
                    "....FGGGF....",
                    "....FGGGF....",
                    "....FGGGF....",
                    "....FFFFF....",
                    ".............",
                    ".CF.......FC.",
                    "..C.......C..",
                    ".............")
            .slice(
                    ".....CCC.....",
                    "..C...V...C..",
                    ".CF...F...FC.",
                    ".............",
                    "....FGGGF....",
                    "C...G...G...C",
                    "CVF.G.H.G.FVC",
                    "C...G...G...C",
                    "....FGGGF....",
                    ".............",
                    ".CF...F...FC.",
                    "..C...V...C..",
                    ".....CCC.....")
            .slice(
                    "...FFFCFFF...",
                    "..VF..V..FV..",
                    ".VF...F...FV.",
                    "FF....E....FF",
                    "F...FGGGF...F",
                    "F...G.H.G...F",
                    "CVFEGHHHGEFVC",
                    "F...G.H.G...F",
                    "F...FGGGF...F",
                    "FF....E....FF",
                    ".VF...F...FV.",
                    "..VF..V..FV..",
                    "...FFFCFFF...")
            .slice(
                    ".....CCC.....",
                    "..C...V...C..",
                    ".CF...F...FC.",
                    ".............",
                    "....FGGGF....",
                    "C...G...G...C",
                    "CVF.G.H.G.FVC",
                    "C...G...G...C",
                    "....FGGGF....",
                    ".............",
                    ".CF...F...FC.",
                    "..C...V...C..",
                    ".....CCC.....")
            .slice(
                    ".............",
                    "..C.......C..",
                    ".CF.......FC.",
                    ".............",
                    "....FFFFF....",
                    "....FGGGF....",
                    "....FGGGF....",
                    "....FGGGF....",
                    "....FFFFF....",
                    ".............",
                    ".CF.......FC.",
                    "..C.......C..",
                    ".............")
            .slice(
                    ".............",
                    "..V.......V..",
                    ".VF.......FV.",
                    ".............",
                    ".............",
                    "......F......",
                    ".....FEF.....",
                    "......F......",
                    ".............",
                    ".............",
                    ".VF.......FV.",
                    "..V.......V..",
                    ".............")
            .slice(
                    ".............",
                    "..CV.....VC..",
                    ".CF.......FC.",
                    ".V.........V.",
                    ".............",
                    ".....CVC.....",
                    ".....VFV.....",
                    ".....CVC.....",
                    ".............",
                    ".V.........V.",
                    ".CF.......FC.",
                    "..CV.....VC..",
                    ".............")
            .slice(
                    "....FCCCF....",
                    "..CC.VFV.CC..",
                    ".CFV..F..VFC.",
                    ".CV...F...VC.",
                    "F...FVVVF...F",
                    "CV..VCCCV..VC",
                    "CFFFVCFCVFFFC",
                    "CV..VCCCV..VC",
                    "F...FVVVF...F",
                    ".CV...F...VC.",
                    ".CFV..F..VFC.",
                    "..CC.VFV.CC..",
                    "....FCCCF....")
            .slice(
                    "...CCCCCCC...",
                    "..CCFVFVFCC..",
                    ".CF...F...FC.",
                    "CC....F....CC",
                    "CF..FFFFF..FC",
                    "CV..FCCCF..VC",
                    "CFFFFCFCFFFFC",
                    "CV..FCCCF..VC",
                    "CF..FFFFF..FC",
                    "CC....F....CC",
                    ".CF...F...FC.",
                    "..CCFVFVFCC..",
                    "...CCCCCCC...")
            .where('.', StructurePredicate.any())
            .where(
                    'K',
                    StructurePredicate.blocks(
                            IntegratedMassFabricator.definition().block()))
            .where('C', StructurePredicate.casingWithParts(ModBlocks.MASS_AGGREGATION_CASING.get()))
            .where('F', StructurePredicate.blocks(ModBlocks.MASS_CONDUIT_FRAME.get()))
            .where('V', StructurePredicate.blocks(ModBlocks.PHASE_CHANGE_HEAT_VENT.get()))
            .where('E', StructurePredicate.blocks(ModBlocks.MASS_FOCUSING_UNIT.get()))
            .where('G', StructurePredicate.blocks(ModBlocks.QUANTUM_CONTAINMENT_GLASS.get()))
            .where('H', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.MASS_AGGREGATION);
    }

    static BlockPos coreCenter(BlockPos controllerPos, Direction facing, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, false, mirrorFront);
        return controllerPos.relative(back, RADIUS).above(CORE_Y_OFFSET);
    }

    static boolean isStateBlock(BlockState state) {
        return FormedActiveBlock.isFormedActive(state) || ActiveFeatureBlock.isActiveFeature(state);
    }

    static void updateBlockState(Level level, BlockPos pos, boolean formed, boolean active) {
        FormedActiveBlock.applyState(level, pos, formed, active);
        ActiveFeatureBlock.applyState(level, pos, formed && active);
    }

    @Override
    protected void onPartCell(Level level, BlockPos pos, boolean formed, boolean active) {
        EnergyCoreBlock.setHidden(level, pos, formed);
        updateBlockState(level, pos, formed, active);
    }
}
