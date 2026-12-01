package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock.Tier;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

/**
 * 一个电压等级的全部仓室。QUARTZ 没有双用仓室，对应字段为 null。
 */
public record MachinePartSet(
        Tier tier,
        BlockSet<MachinePartBlock> inputBus,
        BlockSet<MachinePartBlock> outputBus,
        BlockSet<MachinePartBlock> inputHatch,
        BlockSet<MachinePartBlock> outputHatch,
        @Nullable BlockSet<MachinePartBlock> dualInputHatch,
        @Nullable BlockSet<MachinePartBlock> dualOutputHatch) {

    public List<BlockSet<MachinePartBlock>> all() {
        return Stream.of(inputBus, outputBus, inputHatch, outputHatch, dualInputHatch, dualOutputHatch)
                .filter(Objects::nonNull)
                .toList();
    }
}
