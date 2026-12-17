package com.murthinext.ae2pr.block.machine_part;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

public class DualHatchBlockEntity extends ItemBusBlockEntity {

    private final MachinePartFluidStorage fluidStorage;
    private final FluidPart fluidPart;

    public DualHatchBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
        fluidStorage = new MachinePartFluidStorage(this);
        fluidPart = new FluidPart() {
            @Override
            public BlockPos getPartPos() {
                return worldPosition;
            }

            @Override
            public int tankCount() {
                return fluidStorage.getTankCount();
            }

            @Override
            public FluidTank tank(int index) {
                return fluidStorage.getTank(index);
            }

            @Override
            public boolean isOutput() {
                return fluidStorage.isOutputHatch();
            }

            @Override
            public boolean isRecipeIsolated() {
                return DualHatchBlockEntity.this.isRecipeIsolated();
            }

            @Override
            public void markChanged() {
                fluidStorage.bumpRevision();
                DualHatchBlockEntity.this.setChanged();
            }

            @Override
            public long contentRevision() {
                return fluidStorage.contentRevision();
            }

            @Override
            public void flushAutoTransfer() {
                if (isAutoTransfer() && fluidStorage.isOutputHatch()) {
                    fluidStorage.serverTick();
                }
            }
        };
    }

    public MachinePartFluidStorage getFluidStorage() {
        return fluidStorage;
    }

    @Override
    public FluidPart fluids() {
        return fluidPart;
    }

    @Override
    public void setRecipeIsolated(boolean recipeIsolated) {
        super.setRecipeIsolated(recipeIsolated);
        fluidStorage.bumpRevision();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidStorage.getCapability().cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidStorage.invalidateCaps();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidStorage.reviveCaps();
    }

    @Override
    public void serverTick() {
        super.serverTick();
        if (isAutoTransfer()) {
            fluidStorage.serverTick();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        fluidStorage.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        fluidStorage.load(tag);
    }
}
