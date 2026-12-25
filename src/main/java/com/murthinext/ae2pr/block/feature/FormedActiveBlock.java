package com.murthinext.ae2pr.block.feature;

import com.murthinext.ae2pr.api.def.DisassemblableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class FormedActiveBlock extends DisassemblableBlock {

    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public FormedActiveBlock(Properties properties, int formedLight, int activeLight) {
        super(properties.lightLevel(state -> lightLevel(state, formedLight, activeLight)));
        registerDefaultState(defaultBlockState().setValue(FORMED, false).setValue(ACTIVE, false));
    }

    public static boolean isFormedActive(BlockState state) {
        return state.getBlock() instanceof FormedActiveBlock;
    }

    public static void applyState(Level level, BlockPos pos, boolean formed, boolean active) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof FormedActiveBlock)) {
            return;
        }
        boolean running = formed && active;
        BlockState updated = state.setValue(FORMED, formed).setValue(ACTIVE, running);
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
    }

    private static int lightLevel(BlockState state, int formedLight, int activeLight) {
        if (!state.getValue(FORMED)) {
            return 0;
        }
        return state.getValue(ACTIVE) ? activeLight : formedLight;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED, ACTIVE);
    }
}
