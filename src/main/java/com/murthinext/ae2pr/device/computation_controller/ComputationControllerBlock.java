package com.murthinext.ae2pr.device.computation_controller;

import appeng.block.AEBaseEntityBlock;
import appeng.block.networking.ControllerBlock;
import appeng.block.networking.ControllerBlock.ControllerBlockState;
import appeng.block.networking.ControllerBlock.ControllerRenderType;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.util.InteractionUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class ComputationControllerBlock extends AEBaseEntityBlock<ComputationControllerBlockEntity> {

    public ComputationControllerBlock() {
        super(metalProps().forceSolidOn().strength(6.0F));
        registerDefaultState(defaultBlockState()
                .setValue(ControllerBlock.CONTROLLER_STATE, ControllerBlockState.offline)
                .setValue(ControllerBlock.CONTROLLER_TYPE, ControllerRenderType.block));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ControllerBlock.CONTROLLER_STATE, ControllerBlock.CONTROLLER_TYPE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return updateControllerType(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState updateShape(
            BlockState state,
            Direction facing,
            BlockState facingState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos facingPos) {
        if (level instanceof Level realLevel
                && !realLevel.isClientSide
                && realLevel.getBlockEntity(pos) instanceof ComputationControllerBlockEntity entity) {
            entity.notifyNeighborsChanged();
        }
        return updateControllerType(state, level, pos);
    }

    @Override
    public void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block neighborBlock,
            BlockPos neighborPos,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ComputationControllerBlockEntity entity) {
            entity.notifyNeighborsChanged();
        }
    }

    private BlockState updateControllerType(BlockState baseState, LevelAccessor level, BlockPos pos) {
        ControllerRenderType type = ControllerRenderType.block;

        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();

        boolean xx = isComputationController(level, x - 1, y, z) && isComputationController(level, x + 1, y, z);
        boolean yy = isComputationController(level, x, y - 1, z) && isComputationController(level, x, y + 1, z);
        boolean zz = isComputationController(level, x, y, z - 1) && isComputationController(level, x, y, z + 1);

        if (xx && !yy && !zz) {
            type = ControllerRenderType.column_x;
        } else if (!xx && yy && !zz) {
            type = ControllerRenderType.column_y;
        } else if (!xx && !yy && zz) {
            type = ControllerRenderType.column_z;
        } else if ((xx ? 1 : 0) + (yy ? 1 : 0) + (zz ? 1 : 0) >= 2) {
            type = (Math.abs(x) + Math.abs(y) + Math.abs(z)) % 2 == 0
                    ? ControllerRenderType.inside_a
                    : ControllerRenderType.inside_b;
        }

        return baseState.setValue(ControllerBlock.CONTROLLER_TYPE, type);
    }

    private static boolean isComputationController(LevelAccessor level, int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof ComputationControllerBlock;
    }

    @Override
    public InteractionResult onActivated(
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            @Nullable ItemStack heldItem,
            BlockHitResult hit) {
        if (InteractionUtil.isInAlternateUseMode(player)) {
            return InteractionResult.PASS;
        }
        ComputationControllerBlockEntity entity = getBlockEntity(level, pos);
        if (entity == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            MenuOpener.open(ComputationControllerMenu.TYPE, player, MenuLocators.forBlockEntity(entity));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
