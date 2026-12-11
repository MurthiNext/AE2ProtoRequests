package com.murthinext.ae2pr.device.quantum_interface;

import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import appeng.blockentity.grid.AENetworkBlockEntity;
import appeng.capabilities.Capabilities;
import appeng.me.helpers.MachineSource;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

public class QuantumEntanglementInterfaceBlockEntity extends AENetworkBlockEntity {

    private final IActionSource actionSource = new MachineSource(() -> getMainNode().getNode());
    private final NetworkSink sink = new NetworkSink(this::getMainNode, actionSource, this::getName);
    private LazyOptional<MEStorage> storageCapability = LazyOptional.of(() -> sink);
    private LazyOptional<GenericInternalInventory> genericCapability = LazyOptional.of(() -> sink);

    public QuantumEntanglementInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.QUANTUM_ENTANGLEMENT_INTERFACE.get(), pos, state);
    }

    @Override
    protected IManagedGridNode createMainNode() {
        return super.createMainNode().setFlags(GridFlags.REQUIRE_CHANNEL);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == Capabilities.STORAGE) {
            return storageCapability.cast();
        }
        if (capability == Capabilities.GENERIC_INTERNAL_INV) {
            return genericCapability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        storageCapability.invalidate();
        genericCapability.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        storageCapability = LazyOptional.of(() -> sink);
        genericCapability = LazyOptional.of(() -> sink);
    }
}
