package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public record StructureDiagnostic(
        boolean formed,
        int repeatSlices,
        Mirror mirror,
        int totalCells,
        int matchedCells,
        int missingCount,
        int wrongBlockCount,
        int wrongOrientationCount,
        int pipeDisconnectedCount,
        int maxCountExceededCount,
        int moduleConflictCount,
        int shareConflictCount,
        int unloadedCount,
        List<CellDiagnostic> cells,
        List<CountViolation> countViolations,
        List<ModuleViolation> moduleViolations,
        ModuleSnapshot modules) {

    public static final StructureDiagnostic EMPTY = new StructureDiagnostic(
            false, 0, Mirror.NONE, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), ModuleSnapshot.EMPTY);

    public StructureDiagnostic {
        Objects.requireNonNull(mirror, "mirror");
        Objects.requireNonNull(cells, "cells");
        Objects.requireNonNull(countViolations, "countViolations");
        Objects.requireNonNull(moduleViolations, "moduleViolations");
        Objects.requireNonNull(modules, "modules");
    }

    public enum CellStatus {
        MATCHED,
        MISSING,
        WRONG_BLOCK,
        WRONG_ORIENTATION,
        PIPE_DISCONNECTED,
        MAX_COUNT_EXCEEDED,
        MODULE_CONFLICT,
        SHARE_CONFLICT,
        UNLOADED;

        public boolean isErrorOnExistingBlock() {
            return this == WRONG_BLOCK
                    || this == WRONG_ORIENTATION
                    || this == PIPE_DISCONNECTED
                    || this == MAX_COUNT_EXCEEDED
                    || this == MODULE_CONFLICT
                    || this == SHARE_CONFLICT;
        }

        public boolean isOrientationOrConnectionError() {
            return this == WRONG_ORIENTATION || this == PIPE_DISCONNECTED;
        }
    }

    public record CellDiagnostic(
            BlockPos pos,
            char symbol,
            StructurePredicate predicate,
            CellStatus status,
            BlockState actualState,
            @Nullable Block expectedBlock) {}

    public record CountViolation(
            Kind kind,
            @Nullable Block subjectBlock,
            int actual,
            int limit,
            @Nullable BlockPos samplePos) {

        public enum Kind {
            TOO_FEW,
            TOO_MANY
        }
    }

    public record ModuleViolation(
            ModuleSnapshot.Conflict.Kind kind,
            ModuleType type,
            int actual,
            int limit,
            List<BlockPos> positions,
            @Nullable Block firstBlock,
            @Nullable Block conflictBlock) {}

    public boolean hasBlockingErrors() {
        return wrongBlockCount > 0
                || wrongOrientationCount > 0
                || pipeDisconnectedCount > 0
                || maxCountExceededCount > 0
                || moduleConflictCount > 0
                || shareConflictCount > 0
                || unloadedCount > 0
                || !countViolations.isEmpty()
                || !moduleViolations.isEmpty();
    }

    public boolean hasCriticalErrors() {
        return wrongBlockCount > 0
                || maxCountExceededCount > 0
                || moduleConflictCount > 0
                || shareConflictCount > 0
                || !moduleViolations.isEmpty()
                || countViolations.stream().anyMatch(v -> v.kind() == CountViolation.Kind.TOO_MANY);
    }

    public float completionRatio() {
        return totalCells <= 0 ? 0.0F : Math.min(1.0F, (float) matchedCells / totalCells);
    }
}
