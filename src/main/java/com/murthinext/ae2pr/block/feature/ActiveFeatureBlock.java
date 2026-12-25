package com.murthinext.ae2pr.block.feature;

import com.murthinext.ae2pr.api.def.DisassemblableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class ActiveFeatureBlock extends DisassemblableBlock {

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public ActiveFeatureBlock(Properties properties, int activeLight) {
        super(properties.lightLevel(state -> state.getValue(ACTIVE) ? activeLight : 0));
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    public static boolean isActiveFeature(BlockState state) {
        return state.getBlock() instanceof ActiveFeatureBlock;
    }

    public static void applyState(Level level, BlockPos pos, boolean active) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ActiveFeatureBlock && state.getValue(ACTIVE) != active) {
            level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }
}
