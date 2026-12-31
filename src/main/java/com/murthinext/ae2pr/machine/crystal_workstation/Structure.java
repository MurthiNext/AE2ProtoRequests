package com.murthinext.ae2pr.machine.crystal_workstation;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.Mirror;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

final class Structure extends AbstractStructureFacade {

    private static final int MIN_CASING_COUNT = 45;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .origin(0, 4)
            .slice("AAAAKAAAA", "B#######B", "B#######B", "B#######B", "AAAAAAAAA")
            .slice("AAAAAAAAA", "CDDDDDDDC", "CDDDDDDDC", "CDDDDDDDC", "AAAAAAAAA")
            .slice("AAAAAAAAA", "C#######C", "C###G###C", "C#######C", "AAAAAAAAA")
            .slice("AAAAAAAAA", "CDDDDDDDC", "CDDDDDDDC", "CDDDDDDDC", "AAAAAAAAA")
            .slice("AAAAAAAAA", "B#######B", "B#######B", "B#######B", "AAAAAAAAA")
            .where(
                    'K',
                    StructurePredicate.blocks(CrystalWorkstation.definition().block()))
            .where(
                    'A',
                    StructurePredicate.casingWith(
                            ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get(), MIN_CASING_COUNT, ALL))
            .where('B', StructurePredicate.blocks(ModBlocks.CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING.get()))
            .where('C', StructurePredicate.blocks(ModBlocks.CRYSTAL_ENERGY_INJECTION_CASING.get()))
            .where('D', StructurePredicate.blocks(ModBlocks.CRYSTAL_GLASS.get()))
            .where('G', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    enum PartRole {
        INJECTION,
        GLASS,
        CORE
    }

    static final int PANEL_SIZE = 3;

    record Part(
            BlockPos pos,
            PartRole role,
            @Nullable Direction outward,
            @Nullable Direction depthAxis,
            int panelX,
            int panelY) {}

    private Structure() {
        super(PATTERN, MachinePartFacade.CRYSTAL_ENERGY);
    }

    // 结构深度轴
    static Direction depthAxis(Direction facing, boolean mirrorSide, boolean mirrorFront) {
        return RelativeDirection.BACK.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
    }

    // 结构左右轴
    static Direction sideAxis(Direction facing, boolean mirrorSide, boolean mirrorFront) {
        return RelativeDirection.RIGHT.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
    }

    static List<Part> effectParts(BlockPos controllerPos, Direction facing, boolean mirrorSide, boolean mirrorFront) {
        Direction side = sideAxis(facing, mirrorSide, mirrorFront);
        Direction depth = depthAxis(facing, mirrorSide, mirrorFront);
        List<MultiblockPattern.PatternCell> cells = PATTERN.patternCells(
                controllerPos, facing, Direction.UP, Mirror.of(mirrorSide, mirrorFront), PATTERN.minRepeatSlices());
        MultiblockPattern.PatternCell core = null;
        for (MultiblockPattern.PatternCell cell : cells) {
            if (cell.symbol() == 'G') {
                core = cell;
                break;
            }
        }
        if (core == null) {
            return List.of();
        }
        List<Part> parts = new ArrayList<>(cells.size());
        for (MultiblockPattern.PatternCell cell : cells) {
            PartRole role = switch (cell.symbol()) {
                case 'C' -> PartRole.INJECTION;
                case 'D' -> PartRole.GLASS;
                case 'G' -> PartRole.CORE;
                default -> null;
            };
            if (role == null) {
                continue;
            }
            Direction outward = switch (role) {
                // 压射机械方块按结构左右轴朝外，玻璃按深度轴朝外
                case INJECTION -> cell.col() < core.col() ? side.getOpposite() : side;
                case GLASS -> cell.slice() < core.slice() ? depth.getOpposite() : depth;
                case CORE -> null;
            };
            // 面板内序号：深度 1..3 → 0..2；行号自下而上，贴图行号自上而下，需翻转
            int panelX = cell.slice() - 1;
            int panelY = PANEL_SIZE - cell.row();
            parts.add(new Part(cell.pos(), role, outward, depth, panelX, panelY));
        }
        return parts;
    }

    static BlockPos corePos(BlockPos controllerPos, Direction facing, boolean mirrorFront) {
        return controllerPos
                .relative(RelativeDirection.BACK.getFacing(facing, Direction.UP, false, mirrorFront), 2)
                .above(2);
    }
}
