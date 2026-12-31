package com.murthinext.ae2pr.block.machine_part;

import appeng.block.AEBaseEntityBlock;
import appeng.blockentity.AEBaseBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchBlock;
import com.murthinext.ae2pr.api.wrench.Wrenchable;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractAENetworkHatchBlock<E extends AEBaseBlockEntity> extends AEBaseEntityBlock<E>
        implements Wrenchable, HatchBlock {

    protected AbstractAENetworkHatchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition
                .any()
                .setValue(AbstractHatchBlock.FACING, Direction.NORTH)
                .setValue(AbstractHatchBlock.FORMED, false)
                .setValue(AbstractHatchBlock.STYLE, AbstractHatchBlock.DEFAULT_STYLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AbstractHatchBlock.FACING, AbstractHatchBlock.FORMED, AbstractHatchBlock.STYLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(
                        AbstractHatchBlock.FACING,
                        context.getNearestLookingDirection().getOpposite())
                .setValue(AbstractHatchBlock.FORMED, false)
                .setValue(AbstractHatchBlock.STYLE, AbstractHatchBlock.DEFAULT_STYLE);
    }

    @Override
    public DirectionProperty wrenchFacing() {
        return AbstractHatchBlock.FACING;
    }

    @Override
    public boolean canRotateWithWrench(BlockState state) {
        return !state.getValue(AbstractHatchBlock.FORMED);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        appendHatchDescription(stack, level, tooltip, flag);
        HatchTooltips.appendShare(tooltip, descriptor().sharePolicy());
    }

    protected void appendHatchDescription(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        HatchTooltips.appendDescription(tooltip, descriptor());
    }
}
