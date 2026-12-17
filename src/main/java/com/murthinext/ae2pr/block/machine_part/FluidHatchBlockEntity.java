package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

public class FluidHatchBlockEntity extends BlockEntity implements MachinePart {

    private static final String AUTO_TRANSFER_ID = "autoTransfer";
    private static final String RECIPE_ISOLATED_ID = "recipeIsolated";

    private final MachinePartFluidStorage fluidStorage;
    private final FluidPart fluidPart;
    private boolean autoTransfer = true;
    private boolean recipeIsolated;

    public FluidHatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE_PART.get(), pos, state);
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
                return isOutputHatch();
            }

            @Override
            public boolean isRecipeIsolated() {
                return recipeIsolated;
            }

            @Override
            public void markChanged() {
                fluidStorage.bumpRevision();
                FluidHatchBlockEntity.this.setChanged();
            }

            @Override
            public long contentRevision() {
                return fluidStorage.contentRevision();
            }

            @Override
            public void flushAutoTransfer() {
                if (autoTransfer && isOutputHatch()) {
                    fluidStorage.serverTick();
                }
            }
        };
    }

    public MachinePartFluidStorage getFluidStorage() {
        return fluidStorage;
    }

    @Override
    public BlockPos getPartPos() {
        return worldPosition;
    }

    @Nullable
    @Override
    public ItemPart items() {
        return null;
    }

    @Override
    public FluidPart fluids() {
        return fluidPart;
    }

    @Nullable
    @Override
    public NetworkPart network() {
        return null;
    }

    public int getTankCount() {
        return fluidStorage.getTankCount();
    }

    public FluidTank getTank(int tank) {
        return fluidStorage.getTank(tank);
    }

    public int getCapacityPerTank() {
        return fluidStorage.getCapacityPerTank();
    }

    public List<FluidStack> getFluidSnapshots() {
        return fluidStorage.getFluidSnapshots();
    }

    public boolean isOutputHatch() {
        return MachinePartBlock.isOutput(getBlockState());
    }

    public boolean acceptsPlayerInsert() {
        return !isOutputHatch();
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

    public boolean isAutoTransfer() {
        return autoTransfer;
    }

    public void setAutoTransfer(boolean autoTransfer) {
        this.autoTransfer = autoTransfer;
        setChanged();
    }

    public boolean isRecipeIsolated() {
        return recipeIsolated;
    }

    public void setRecipeIsolated(boolean recipeIsolated) {
        this.recipeIsolated = recipeIsolated;
        fluidStorage.bumpRevision();
        setChanged();
    }

    public void serverTick() {
        if (autoTransfer) {
            fluidStorage.serverTick();
        }
    }

    public void applyClientFluid(int tank, FluidStack fluid) {
        fluidStorage.applyClientFluid(tank, fluid);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        fluidStorage.save(tag);
        tag.putBoolean(AUTO_TRANSFER_ID, autoTransfer);
        tag.putBoolean(RECIPE_ISOLATED_ID, recipeIsolated);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        fluidStorage.load(tag);
        if (tag.contains(AUTO_TRANSFER_ID)) {
            autoTransfer = tag.getBoolean(AUTO_TRANSFER_ID);
        }
        recipeIsolated = tag.getBoolean(RECIPE_ISOLATED_ID);
    }
}
