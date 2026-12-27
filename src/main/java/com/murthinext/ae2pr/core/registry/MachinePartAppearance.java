package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.multiblock.StructureHook;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class MachinePartAppearance {

    private MachinePartAppearance() {}

    static void install() {
        StructureHook.install(
                () -> Stream.concat(
                                ModBlocks.machineParts().stream().map(BlockSet::get),
                                Stream.<Block>of(ModBlocks.ME_PATTERN_BUFFER.get()))
                        .toList(),
                ModBlocks.ME_NETWORK_ACCESS_HATCH::get,
                MachinePartAppearance::apply);
    }

    private static void apply(Level level, BlockPos pos, boolean formed, int style, boolean active) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof EnergyCoreBlock) {
            EnergyCoreBlock.setActive(level, pos, formed && active);
            return;
        }
        if (state.getBlock() instanceof FormedActiveBlock) {
            FormedActiveBlock.applyState(level, pos, formed, active);
            return;
        }
        int targetStyle = formed ? style : MachinePartBlock.DEFAULT_STYLE;
        BlockState updated = state;
        if (state.getBlock() instanceof MachinePartBlock
                || state.is(ModBlocks.ME_NETWORK_ACCESS_HATCH.get())
                || state.is(ModBlocks.ME_PATTERN_BUFFER.get())) {
            if (state.getValue(MachinePartBlock.FORMED) != formed) {
                updated = updated.setValue(MachinePartBlock.FORMED, formed);
            }
            if (updated.getValue(MachinePartBlock.STYLE) != targetStyle) {
                updated = updated.setValue(MachinePartBlock.STYLE, targetStyle);
            }
        } else {
            return;
        }
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
    }
}
