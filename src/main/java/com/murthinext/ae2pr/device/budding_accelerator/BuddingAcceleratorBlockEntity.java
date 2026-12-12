package com.murthinext.ae2pr.device.budding_accelerator;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.RelativeSide;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkBlockEntity;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class BuddingAcceleratorBlockEntity extends AENetworkBlockEntity {

    // 固定周期唤醒，不随网络负载调整
    private static final TickingRequest TICKING = new TickingRequest(
            ExtraConfig.BUDDING_ACCELERATOR_INTERVAL_TICKS,
            ExtraConfig.BUDDING_ACCELERATOR_INTERVAL_TICKS,
            false,
            false);

    public BuddingAcceleratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BUDDING_ACCELERATOR.get(), pos, state);
        getMainNode()
                .setFlags()
                .setIdlePowerUsage(ExtraConfig.BUDDING_ACCELERATOR_POWER_PER_TICK)
                .addService(IGridTickable.class, new GridTickable());
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return orientation.getSides(EnumSet.of(RelativeSide.FRONT, RelativeSide.BACK));
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.COVERED;
    }

    private final class GridTickable implements IGridTickable {

        @Override
        public TickingRequest getTickingRequest(IGridNode node) {
            return TICKING;
        }

        @Override
        public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
            if (getMainNode().isPowered() && level instanceof ServerLevel serverLevel) {
                BuddingGrowth.accelerate(serverLevel, worldPosition, serverLevel.getRandom());
            }
            return TickRateModulation.SAME;
        }
    }
}
