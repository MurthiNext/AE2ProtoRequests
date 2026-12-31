package com.murthinext.ae2pr.block.machine_part;

import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.DEFAULT_STYLE;
import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.FACING;
import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.FORMED;
import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.STYLE;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.wrench.Wrenchable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

public final class MEDataLinkHatchBlock extends Block implements EntityBlock, Wrenchable {

    public MEDataLinkHatchBlock() {
        super(BlockProperties.metal(MapColor.METAL));
        registerDefaultState(stateDefinition
                .any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FORMED, false)
                .setValue(STYLE, DEFAULT_STYLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED, STYLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getNearestLookingDirection().getOpposite())
                .setValue(FORMED, false)
                .setValue(STYLE, DEFAULT_STYLE);
    }

    @Override
    public DirectionProperty wrenchFacing() {
        return FACING;
    }

    @Override
    public boolean canRotateWithWrench(BlockState state) {
        return !state.getValue(FORMED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MEDataLinkHatchBlockEntity(pos, state);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ae2pr.me_data_link_hatch"));
    }
}
