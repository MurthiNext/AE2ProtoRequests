package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class ItemBusBlockEntity extends BlockEntity implements MachinePart {

    private static final String STORAGE_ID = "storage";
    private static final String AUTO_TRANSFER_ID = "autoTransfer";
    private static final String RECIPE_ISOLATED_ID = "recipeIsolated";

    private boolean autoTransfer = true;
    private boolean recipeIsolated;
    private long contentRevision;

    private final ItemStackHandler storage;
    private final ItemPart itemPart;

    private final IItemHandler exposedStorage;
    private LazyOptional<IItemHandler> storageCapability;

    public ItemBusBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE_PART.get(), pos, state);
        int slotLimit = MachinePartBlock.itemCapacity(state);
        this.storage = new ItemStackHandler(MachinePartBlock.itemSlotCount(state)) {
            @Override
            public int getSlotLimit(int slot) {
                return slotLimit;
            }

            @Override
            protected int getStackLimit(int slot, ItemStack stack) {
                // 放开原版 64 的堆叠截断，按槽位上限判断
                return getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                // 单槽仅一类：空槽接受任意物品，非空槽只接受同种物品
                ItemStack current = getStackInSlot(slot);
                return current.isEmpty() || ItemStack.isSameItemSameTags(current, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                contentRevision++;
                setChanged();
            }

            @Override
            public CompoundTag serializeNBT() {
                CompoundTag tag = super.serializeNBT();
                ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
                for (int i = 0; i < items.size(); i++) {
                    CompoundTag item = items.getCompound(i);
                    item.putInt("Count", getStackInSlot(item.getInt("Slot")).getCount());
                }
                return tag;
            }

            @Override
            public void deserializeNBT(CompoundTag tag) {
                ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
                for (int slot = 0; slot < getSlots(); slot++) {
                    setStackInSlot(slot, ItemStack.EMPTY);
                }
                for (int i = 0; i < items.size(); i++) {
                    CompoundTag item = items.getCompound(i).copy();
                    int slot = item.getInt("Slot");
                    if (slot >= 0 && slot < getSlots()) {
                        int count = item.getInt("Count");
                        item.putByte("Count", (byte) 1);
                        ItemStack stack = ItemStack.of(item);
                        stack.setCount(count);
                        setStackInSlot(slot, stack);
                    }
                }
            }
        };
        IItemHandler externalStorage = new IItemHandler() {
            @Override
            public int getSlots() {
                return storage.getSlots();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return storage.getStackInSlot(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return stack;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return storage.extractItem(slot, amount, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                return storage.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return false;
            }
        };
        this.exposedStorage = isOutputBus() ? externalStorage : storage;
        this.storageCapability = LazyOptional.of(() -> exposedStorage);
        this.itemPart = new ItemPart() {
            @Override
            public BlockPos getPartPos() {
                return worldPosition;
            }

            @Override
            public IItemHandlerModifiable storage() {
                return storage;
            }

            @Override
            public int slotCount() {
                return storage.getSlots();
            }

            @Override
            public boolean isOutput() {
                return isOutputBus();
            }

            @Override
            public boolean isRecipeIsolated() {
                return recipeIsolated;
            }

            @Override
            public long contentRevision() {
                return contentRevision;
            }

            @Override
            public void flushAutoTransfer() {
                flushItemAutoTransfer();
            }
        };
    }

    @Override
    public BlockPos getPartPos() {
        return worldPosition;
    }

    @Override
    public ItemPart items() {
        return itemPart;
    }

    @Nullable
    @Override
    public FluidPart fluids() {
        return null;
    }

    @Nullable
    @Override
    public NetworkPart network() {
        return null;
    }

    public ItemStackHandler getStorage() {
        return storage;
    }

    public int getSlotCount() {
        return storage.getSlots();
    }

    public List<ItemStack> getStorageSnapshots() {
        List<ItemStack> stacks = new ArrayList<>(storage.getSlots());
        for (int slot = 0; slot < storage.getSlots(); slot++) {
            stacks.add(storage.getStackInSlot(slot).copy());
        }
        return stacks;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return storageCapability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        storageCapability.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        storageCapability = LazyOptional.of(() -> exposedStorage);
    }

    public boolean acceptsPlayerInsert() {
        return !isOutputBus();
    }

    public boolean isOutputBus() {
        return MachinePartBlock.isOutput(getBlockState());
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
        contentRevision++;
        setChanged();
    }

    // 与朝向面的外部容器搬运物品
    public void serverTick() {
        flushItemAutoTransfer();
    }

    private void flushItemAutoTransfer() {
        if (!autoTransfer || level == null || level.isClientSide) {
            return;
        }
        boolean output = isOutputBus();
        if (output ? isStorageEmpty() : isStorageFull()) {
            return;
        }
        Direction facing = getBlockState().getValue(MachinePartBlock.FACING);
        BlockEntity target = level.getBlockEntity(worldPosition.relative(facing));
        if (target == null) {
            return;
        }
        IItemHandler handler = target.getCapability(ForgeCapabilities.ITEM_HANDLER, facing.getOpposite())
                .orElse(null);
        if (handler == null) {
            return;
        }
        if (output) {
            pushItems(handler);
        } else {
            pullItems(handler);
        }
    }

    private boolean isStorageEmpty() {
        for (int slot = 0; slot < storage.getSlots(); slot++) {
            if (!storage.getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean isStorageFull() {
        for (int slot = 0; slot < storage.getSlots(); slot++) {
            ItemStack stack = storage.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < storage.getSlotLimit(slot)) {
                return false;
            }
        }
        return true;
    }

    private void pullItems(IItemHandler source) {
        for (int slot = 0; slot < source.getSlots(); slot++) {
            ItemStack available = source.extractItem(slot, Integer.MAX_VALUE, true);
            if (available.isEmpty()) {
                continue;
            }
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(storage, available, true);
            int movable = available.getCount() - remainder.getCount();
            if (movable <= 0) {
                continue;
            }
            ItemStack taken = source.extractItem(slot, movable, false);
            ItemHandlerHelper.insertItemStacked(storage, taken, false);
        }
    }

    private void pushItems(IItemHandler target) {
        for (int slot = 0; slot < storage.getSlots(); slot++) {
            ItemStack content = storage.getStackInSlot(slot);
            if (content.isEmpty()) {
                continue;
            }
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(target, content.copy(), false);
            int moved = content.getCount() - remainder.getCount();
            if (moved <= 0) {
                continue;
            }
            int left = content.getCount() - moved;
            storage.setStackInSlot(slot, left > 0 ? content.copyWithCount(left) : ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(STORAGE_ID, storage.serializeNBT());
        tag.putBoolean(AUTO_TRANSFER_ID, autoTransfer);
        tag.putBoolean(RECIPE_ISOLATED_ID, recipeIsolated);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(STORAGE_ID)) {
            storage.deserializeNBT(tag.getCompound(STORAGE_ID));
        }
        if (tag.contains(AUTO_TRANSFER_ID)) {
            autoTransfer = tag.getBoolean(AUTO_TRANSFER_ID);
        }
        recipeIsolated = tag.getBoolean(RECIPE_ISOLATED_ID);
    }
}
