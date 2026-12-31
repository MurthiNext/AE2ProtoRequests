package com.murthinext.ae2pr.block.machine_part;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class AbstractBasicHatchBlockEntity extends AbstractHatchBlockEntity<Void> {

    private static final String AUTO_TRANSFER_ID = "autoTransfer";
    private static final String RECIPE_ISOLATED_ID = "recipeIsolated";

    private boolean autoTransfer = true;
    private boolean recipeIsolated;

    protected AbstractBasicHatchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
        onRecipeIsolationChanged();
        setChanged();
    }

    protected void onRecipeIsolationChanged() {}

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(AUTO_TRANSFER_ID, autoTransfer);
        tag.putBoolean(RECIPE_ISOLATED_ID, recipeIsolated);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(AUTO_TRANSFER_ID)) {
            autoTransfer = tag.getBoolean(AUTO_TRANSFER_ID);
        }
        recipeIsolated = tag.getBoolean(RECIPE_ISOLATED_ID);
    }
}
