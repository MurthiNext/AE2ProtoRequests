package com.murthinext.ae2pr.machine.crystal_reactor;

import com.murthinext.ae2pr.api.BlockProperties;
import com.murthinext.ae2pr.api.machine.CoreLight;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class CrystalReactor {

    public static final CoreLight CORE_LIGHT = new CoreLight() {
        @Override
        public boolean matches(BlockState state) {
            return state.is(definition().block());
        }

        @Override
        public void apply(Level level, BlockPos pos, BlockState state, boolean lit) {
            if (state.getValue(CoreBlock.LIT) != lit) {
                level.setBlock(pos, state.setValue(CoreBlock.LIT, lit), Block.UPDATE_ALL);
            }
        }
    };

    private static MachineDefinition<Core> definition;

    private CrystalReactor() {}

    public static MachineDefinition<?> register() {
        definition = MachineDefinition.custom(
                ModBlocks.HIGH_ENERGY_CORE, "crystal_reactor_core", Core.class, Core::new, null, 0);
        return definition;
    }

    public static Block createCoreBlock() {
        return new CoreBlock(BlockProperties.metal());
    }

    public static MachineDefinition<?> definition() {
        return registered();
    }

    public static MultiblockPattern pattern() {
        return Structure.PATTERN;
    }

    public static boolean isHidden(BlockState state) {
        return state.is(definition().block()) && state.getValue(CoreBlock.PHASE_HIDDEN);
    }

    public static void setHidden(Level level, BlockPos pos, boolean hidden) {
        BlockState state = level.getBlockState(pos);
        if (state.is(definition().block()) && state.getValue(CoreBlock.PHASE_HIDDEN) != hidden) {
            level.setBlock(pos, state.setValue(CoreBlock.PHASE_HIDDEN, hidden), Block.UPDATE_CLIENTS);
        }
    }

    static MachineDefinition<Core> registered() {
        return Objects.requireNonNull(definition, "Crystal reactor not registered");
    }
}
