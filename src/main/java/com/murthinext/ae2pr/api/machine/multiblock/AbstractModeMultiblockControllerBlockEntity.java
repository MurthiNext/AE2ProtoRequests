package com.murthinext.ae2pr.api.machine.multiblock;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class AbstractModeMultiblockControllerBlockEntity<T extends Enum<T> & MultiblockMode>
        extends AbstractMultiblockControllerBlockEntity {

    private static final String MODE_ID = "mode";

    private final List<T> modes;
    private T mode;

    @SuppressWarnings("unchecked") // Builder.modes 的枚举类型约束保证元素类型为 T
    protected AbstractModeMultiblockControllerBlockEntity(
            MultiblockMachineDefinition<?> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
        this.modes = definition.modes().stream().map(mode -> (T) mode).toList();
        if (modes.isEmpty()) {
            throw new IllegalStateException("Machine has no modes: " + definition.id());
        }
        this.mode = modes.get(0);
    }

    public final T getMode() {
        return mode;
    }

    @Override
    protected final RecipeType<?> recipeType() {
        return mode.recipeType();
    }

    // 作业期间禁止切换，避免配置与已扣料作业不一致
    public boolean switchMode() {
        if (level == null || level.isClientSide || isBusy()) {
            return false;
        }
        int next = modes.indexOf(mode.next());
        mode = modes.get(next >= 0 ? next : 0);
        clearPause();
        wakeUpJobSearch();
        markStateChanged();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(MODE_ID, mode.id());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        String id = tag.getString(MODE_ID);
        for (T candidate : modes) {
            if (candidate.id().equals(id)) {
                mode = candidate;
                return;
            }
        }
        mode = modes.get(0);
    }
}
