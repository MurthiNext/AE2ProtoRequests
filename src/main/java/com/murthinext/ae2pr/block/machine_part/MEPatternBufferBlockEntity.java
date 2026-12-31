package com.murthinext.ae2pr.block.machine_part;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public final class MEPatternBufferBlockEntity extends AbstractPatternBufferBlockEntity {

    private static final String PATTERNS = "patterns";
    private static final String SHARED_ITEMS = "shared_items";
    private static final String SHARED_FLUIDS = "shared_fluids";

    private final ItemStackHandler patterns = new ItemStackHandler(SIZE) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !isLocked(slot) && decode(stack) != null;
        }

        @Override
        protected void onContentsChanged(int slot) {
            buffers[slot].details = decode(getStackInSlot(slot));
            syncVersion++;
            markBufferChanged();
            channelRequest.refreshServices();
            notifyMirrors(true);
        }
    };

    private final ItemStackHandler sharedItems = new ItemStackHandler(SHARED_SIZE) {
        @Override
        protected void onContentsChanged(int slot) {
            syncVersion++;
            markBufferChanged();
            notifyMirrors(false);
        }
    };

    private final List<FluidTank> sharedFluids = new ArrayList<>(SHARED_SIZE);
    private final int[] slotCursors = new int[SIZE];
    private int nextSlot;
    private long syncVersion;

    public MEPatternBufferBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ME_PATTERN_BUFFER.get(), pos, state);
        for (int i = 0; i < SHARED_SIZE; i++) {
            sharedFluids.add(new FluidTank(SHARED_TANK_CAPACITY) {
                @Override
                protected void onContentsChanged() {
                    syncVersion++;
                    markBufferChanged();
                    notifyMirrors(false);
                }
            });
        }
    }

    ItemStackHandler patterns() {
        return patterns;
    }

    ItemStackHandler sharedItems() {
        return sharedItems;
    }

    List<FluidTank> sharedFluids() {
        return sharedFluids;
    }

    FluidTank sharedTank(int slot) {
        return sharedFluids.get(slot);
    }

    @Nullable
    IPatternDetails slotDetails(int slot) {
        return buffers[slot].details;
    }

    long syncVersion() {
        return syncVersion;
    }

    int advanceSlotCursor(int slotIndex, int targetCount, long batches) {
        if (targetCount <= 1) {
            return 0;
        }
        int start = Math.floorMod(slotCursors[slotIndex], targetCount);
        int step = (int) Math.floorMod(batches, targetCount);
        slotCursors[slotIndex] = (start + step) % targetCount;
        return start;
    }

    @Override
    ItemStackHandler menuPatterns() {
        return patterns;
    }

    @Override
    ItemStackHandler menuSharedItems() {
        return sharedItems;
    }

    @Override
    FluidStack menuSharedFluid(int slot) {
        return sharedFluids.get(slot).getFluid();
    }

    @Override
    FluidTank editableSharedTank(int slot) {
        return sharedFluids.get(slot);
    }

    @Override
    IItemHandler catalystItems() {
        return sharedItems;
    }

    @Override
    List<FluidTank> catalystFluids() {
        return sharedFluids;
    }

    @Override
    int findReceivableSlot(int preferredSlot, IPatternDetails baseDetails) {
        if (preferredSlot >= 0 && preferredSlot < SIZE && baseDetails.equals(buffers[preferredSlot].details)) {
            GlobalPos pos = globalPos();
            if (pos != null && !PatternBufferMirrorRegistry.mirrorsOf(pos).isEmpty()) {
                return preferredSlot;
            }
        }
        for (int offset = 0; offset < SIZE; offset++) {
            int index = (nextSlot + offset) % SIZE;
            if (baseDetails.equals(buffers[index].details)) {
                nextSlot = (index + 1) % SIZE;
                return index;
            }
        }
        return -1;
    }

    @Override
    void appendExtraStoredContents(Map<AEKey, BigInteger> totals) {
        for (int i = 0; i < SHARED_SIZE; i++) {
            ItemStack stack = sharedItems.getStackInSlot(i);
            if (!stack.isEmpty()) {
                AEKey key = AEItemKey.of(stack);
                if (key != null) {
                    totals.merge(key, BigInteger.valueOf(stack.getCount()), BigInteger::add);
                }
            }
        }
        for (FluidTank tank : sharedFluids) {
            FluidStack fluid = tank.getFluid();
            if (!fluid.isEmpty()) {
                AEKey key = AEFluidKey.of(fluid);
                if (key != null) {
                    totals.merge(key, BigInteger.valueOf(fluid.getAmount()), BigInteger::add);
                }
            }
        }
    }

    @Override
    void onChannelRefresh() {
        notifyMirrorsStateChanged();
    }

    @Override
    protected void onBindingsChanged() {
        notifyMirrorsStateChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            for (int i = 0; i < SIZE; i++) {
                buffers[i].details = decode(patterns.getStackInSlot(i));
            }
            syncVersion++;
            channelRequest.refreshServices();
            notifyMirrors(true);
        }
    }

    @Override
    public void onChunkUnloaded() {
        notifyMirrorsUnloaded();
        super.onChunkUnloaded();
    }

    void onBlockRemoved() {
        dropContents();
        GlobalPos pos = globalPos();
        if (pos != null && level != null && !level.isClientSide) {
            for (MEPatternBufferMirrorBlockEntity mirror : PatternBufferMirrorRegistry.mirrorsOf(pos)) {
                mirror.onMasterDestroyed();
            }
        }
    }

    private void notifyMirrors(boolean patternsChanged) {
        GlobalPos pos = globalPos();
        if (pos == null || level == null || level.isClientSide) {
            return;
        }
        for (MEPatternBufferMirrorBlockEntity mirror : PatternBufferMirrorRegistry.mirrorsOf(pos)) {
            mirror.syncFromMaster(this, patternsChanged);
        }
    }

    private void notifyMirrorsStateChanged() {
        GlobalPos pos = globalPos();
        if (pos == null || level == null || level.isClientSide) {
            return;
        }
        for (MEPatternBufferMirrorBlockEntity mirror : PatternBufferMirrorRegistry.mirrorsOf(pos)) {
            mirror.onMasterOnlineStateChanged();
        }
    }

    private void notifyMirrorsUnloaded() {
        GlobalPos pos = globalPos();
        if (pos == null || level == null || level.isClientSide) {
            return;
        }
        for (MEPatternBufferMirrorBlockEntity mirror : PatternBufferMirrorRegistry.mirrorsOf(pos)) {
            mirror.onMasterOnlineStateChanged();
        }
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        if (!isOnline()) {
            return List.of();
        }
        Set<IPatternDetails> available = new LinkedHashSet<>();
        for (PatternSlot slot : buffers) {
            if (slot.details != null) {
                available.add(slot.details);
            }
        }
        return List.copyOf(available);
    }

    @Override
    public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
        return PatternBufferDispatcher.dispatch(this, details, inputs, networkGrid());
    }

    void dropContents() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (int i = 0; i < SIZE; i++) {
            Block.popResource(level, worldPosition, patterns.getStackInSlot(i));
        }
        dropBufferedSlots();
        for (int i = 0; i < SHARED_SIZE; i++) {
            Block.popResource(level, worldPosition, sharedItems.getStackInSlot(i));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(PATTERNS, patterns.serializeNBT());
        tag.put(SHARED_ITEMS, sharedItems.serializeNBT());
        if (sharedFluids.stream().anyMatch(tank -> !tank.isEmpty())) {
            ListTag fluids = new ListTag();
            for (FluidTank tank : sharedFluids) {
                fluids.add(tank.writeToNBT(new CompoundTag()));
            }
            tag.put(SHARED_FLUIDS, fluids);
        }
        saveBuffers(tag, false);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadItems(tag, PATTERNS, patterns);
        loadItems(tag, SHARED_ITEMS, sharedItems);
        ListTag fluids = tag.getList(SHARED_FLUIDS, Tag.TAG_COMPOUND);
        for (int i = 0; i < SHARED_SIZE; i++) {
            sharedTank(i).setFluid(FluidStack.loadFluidStackFromNBT(fluids.getCompound(i)));
        }
        loadBuffers(tag, false);
    }
}
