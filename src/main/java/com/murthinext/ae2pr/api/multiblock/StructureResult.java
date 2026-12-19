package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

public record StructureResult(
        boolean formed,
        int repeatSlices,
        Mirror mirror,
        int mismatches,
        @Nullable BlockPos mismatchPos,
        char expected,
        @Nullable Block found,
        List<BlockPos> cells,
        ModuleSnapshot modules,
        boolean fromCache) {

    public static final StructureResult EMPTY =
            new StructureResult(false, 0, Mirror.NONE, 0, null, ' ', null, List.of(), ModuleSnapshot.EMPTY, false);

    public StructureResult {
        Objects.requireNonNull(mirror, "mirror");
    }

    public StructureResult asCached() {
        return new StructureResult(
                formed,
                repeatSlices,
                mirror,
                mismatches,
                mismatchPos,
                expected,
                found,
                cells,
                modules,
                true);
    }
}
