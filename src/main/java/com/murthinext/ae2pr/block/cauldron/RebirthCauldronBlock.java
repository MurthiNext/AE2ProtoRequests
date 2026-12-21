package com.murthinext.ae2pr.block.cauldron;

import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class RebirthCauldronBlock extends AbstractCauldronBlock implements EntityBlock {

    public static final int LIGHT_LEVEL = 6;

    public RebirthCauldronBlock(Properties properties) {
        super(properties, RebirthCauldronInteractions.interactions());
    }

    @Override
    public boolean isFull(BlockState state) {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RebirthCauldronBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.REBIRTH_CAULDRON.get()) {
            return null;
        }
        return (tickerLevel, pos, tickerState, blockEntity) -> {
            if (blockEntity instanceof RebirthCauldronBlockEntity cauldron) {
                RebirthCauldronBlockEntity.serverTick(tickerLevel, pos, tickerState, cauldron);
            }
        };
    }
}
