package com.murthinext.ae2pr.block.machine_part;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.me.helpers.MachineSource;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelRequest;
import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.api.machine.multiblock.port.PartInventory;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseHandler;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractPatternBufferBlockEntity extends AbstractAdvancedHatchBlockEntity<Void>
        implements MachinePart.PatternPart, ICraftingProvider {

    static final int ROWS = 4;
    static final int COLUMNS = 9;
    static final int SIZE = ROWS * COLUMNS;
    static final int SHARED_COLUMNS = 3;
    static final int SHARED_SIZE = SHARED_COLUMNS * SHARED_COLUMNS;
    static final int SHARED_TANK_CAPACITY = FluidType.BUCKET_VOLUME;

    static final int STATUS_OFFLINE = 0;
    static final int STATUS_ONLINE = 1;
    static final int STATUS_UNBOUND = 2;

    private static final String BUFFERS = "buffers";
    private static final String SLOT = "slot";
    private static final String KEYS = "keys";
    private static final String KEY = "key";
    private static final String AMOUNT = "amount";
    private static final String PATTERN_STACK = "pattern";
    private static final BigInteger MAX_RETURN_AMOUNT = BigInteger.valueOf(Long.MAX_VALUE);

    final ChannelRequest channelRequest = new ChannelRequest(this, 1, new ChannelRequest.Services() {
        @Override
        public void register(IManagedGridNode node) {
            node.addService(ICraftingProvider.class, AbstractPatternBufferBlockEntity.this);
        }

        @Override
        public void refresh(IManagedGridNode node) {
            ICraftingProvider.requestUpdate(node);
            onChannelRefresh();
        }
    });

    final IActionSource actionSource = new MachineSource(() -> {
        IManagedGridNode node = channelRequest.serviceNode();
        return node != null ? node.getNode() : null;
    });

    final PatternSlot[] buffers = new PatternSlot[SIZE];
    long contentRevision;

    AbstractPatternBufferBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        for (int i = 0; i < SIZE; i++) {
            buffers[i] = new PatternSlot(i);
        }
    }

    @Nullable
    IPatternDetails decode(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return null;
        }
        IPatternDetails details = PatternDetailsHelper.decodePattern(stack, level);
        return details != null && details.supportsPushInputsToExternalInventory() ? details : null;
    }

    @Nullable
    GlobalPos globalPos() {
        return level == null ? null : GlobalPos.of(level.dimension(), worldPosition);
    }

    boolean isLocalOnline() {
        return channelRequest.isOnline();
    }

    boolean isOnline() {
        return isLocalOnline();
    }

    int menuOnlineStatus() {
        return isOnline() ? STATUS_ONLINE : STATUS_OFFLINE;
    }

    boolean canReturnToNetwork() {
        return isLocalOnline();
    }

    @Nullable
    IGrid networkGrid() {
        IManagedGridNode node = channelRequest.serviceNode();
        if (node == null || node.getNode() == null) {
            return null;
        }
        return node.getGrid();
    }

    boolean isControllerAccepting() {
        for (ControllerHost host : bindings.hosts()) {
            if (!host.isControllerRemoved() && host.isFormed() && !host.isWorkPaused() && !host.isPaused()) {
                return true;
            }
        }
        return false;
    }

    boolean isLocked(int slot) {
        return !buffers[slot].keys.isEmpty();
    }

    boolean hasBufferedContent() {
        for (PatternSlot slot : buffers) {
            if (!slot.keys.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    boolean returnBufferedToNetwork() {
        if (level == null || level.isClientSide) {
            return false;
        }
        MEStorage storage = localNetworkStorage();
        if (storage == null) {
            return false;
        }
        boolean changed = false;
        for (int i = 0; i < SIZE; i++) {
            PatternSlot slot = buffers[i];
            if (!slot.keys.isEmpty()) {
                boolean slotChanged = slot.returnAll(storage);
                changed |= slotChanged;
                if (slotChanged && slot.keys.isEmpty()) {
                    onSlotEmptied(i);
                }
            }
        }
        if (changed) {
            markBufferChanged();
        }
        return changed;
    }

    @Nullable
    private MEStorage localNetworkStorage() {
        if (!isLocalOnline()) {
            return null;
        }
        IGrid grid = networkGrid();
        return grid == null ? null : grid.getStorageService().getInventory();
    }

    void markBufferChanged() {
        contentRevision++;
        setChanged();
    }

    void dropBufferedSlots() {
        if (level == null || level.isClientSide) {
            return;
        }
        net.minecraft.resources.ResourceLocation id =
                BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock());
        for (int i = 0; i < SIZE; i++) {
            if (isLocked(i)) {
                CollapseHandler.dropBufferedContents(level, worldPosition, id, buffers[i].keys);
                buffers[i].keys.clear();
                buffers[i].patternStack = ItemStack.EMPTY;
            }
        }
    }

    void saveBuffers(CompoundTag tag, boolean savePatternStack) {
        ListTag list = new ListTag();
        for (int i = 0; i < SIZE; i++) {
            if (!isLocked(i)) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putInt(SLOT, i);
            if (savePatternStack && !buffers[i].patternStack.isEmpty()) {
                entry.put(PATTERN_STACK, buffers[i].patternStack.save(new CompoundTag()));
            }
            ListTag keys = new ListTag();
            buffers[i].keys.forEach((key, amount) -> {
                CompoundTag keyTag = new CompoundTag();
                keyTag.put(KEY, key.toTagGeneric());
                keyTag.putByteArray(AMOUNT, amount.toByteArray());
                keys.add(keyTag);
            });
            entry.put(KEYS, keys);
            list.add(entry);
        }
        tag.put(BUFFERS, list);
    }

    void loadBuffers(CompoundTag tag, boolean loadPatternStack) {
        for (PatternSlot buffer : buffers) {
            buffer.keys.clear();
            buffer.details = null;
            buffer.patternStack = ItemStack.EMPTY;
        }
        ListTag list = tag.getList(BUFFERS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int index = entry.getInt(SLOT);
            if (index < 0 || index >= SIZE) {
                continue;
            }
            if (loadPatternStack && entry.contains(PATTERN_STACK, Tag.TAG_COMPOUND)) {
                buffers[index].patternStack = ItemStack.of(entry.getCompound(PATTERN_STACK));
            }
            ListTag keys = entry.getList(KEYS, Tag.TAG_COMPOUND);
            for (int j = 0; j < keys.size(); j++) {
                CompoundTag keyTag = keys.getCompound(j);
                AEKey key = AEKey.fromTagGeneric(keyTag.getCompound(KEY));
                byte[] amount = keyTag.getByteArray(AMOUNT);
                if (key != null && amount.length > 0) {
                    buffers[index].add(key, new BigInteger(amount));
                }
            }
        }
    }

    static void loadItems(CompoundTag tag, String name, ItemStackHandler inventory) {
        CompoundTag saved = tag.getCompound(name).copy();
        saved.putInt("Size", inventory.getSlots());
        inventory.deserializeNBT(saved);
    }

    public Map<AEKey, BigInteger> storedContents() {
        Map<AEKey, BigInteger> totals = new LinkedHashMap<>();
        for (PatternSlot slot : buffers) {
            slot.keys.forEach((key, amount) -> totals.merge(key, amount, BigInteger::add));
        }
        appendExtraStoredContents(totals);
        return Collections.unmodifiableMap(totals);
    }

    void appendExtraStoredContents(Map<AEKey, BigInteger> totals) {}

    void onChannelRefresh() {}

    void onSlotEmptied(int index) {}

    abstract ItemStackHandler menuPatterns();

    abstract ItemStackHandler menuSharedItems();

    abstract FluidStack menuSharedFluid(int slot);

    @Nullable
    FluidTank editableSharedTank(int slot) {
        return null;
    }

    boolean isMirrorMenu() {
        return false;
    }

    @Nullable
    GlobalPos menuBoundMaster() {
        return null;
    }

    abstract IItemHandler catalystItems();

    abstract List<FluidTank> catalystFluids();

    abstract int findReceivableSlot(int preferredSlot, IPatternDetails baseDetails);

    void acceptSlotBatch(
            int slotIndex, IPatternDetails baseDetails, ItemStack patternStack, Map<AEKey, BigInteger> batch) {
        PatternSlot slot = buffers[slotIndex];
        if (slot.details == null) {
            slot.details = baseDetails;
        }
        if (slot.patternStack.isEmpty() && !patternStack.isEmpty()) {
            slot.patternStack = patternStack.copy();
        }
        batch.forEach(slot::add);
        markBufferChanged();
    }

    @Override
    public ChannelRequest channelRequest() {
        return channelRequest;
    }

    @Override
    public boolean isBusy() {
        return !isOnline() || !isControllerAccepting();
    }

    @Override
    public long contentRevision() {
        return contentRevision;
    }

    @Override
    public List<BufferedPattern> bufferedPatterns(ControllerHost host) {
        if (!bindings.contains(host) || !host.isFormed() || host.isControllerRemoved() || !isOnline()) {
            return List.of();
        }
        List<BufferedPattern> pending = new ArrayList<>();
        for (PatternSlot slot : buffers) {
            if (slot.details != null && !slot.keys.isEmpty()) {
                pending.add(slot);
            }
        }
        return pending;
    }

    @Override
    public BlockPos getPartPos() {
        return worldPosition;
    }

    @Override
    public ItemPart items() {
        return null;
    }

    @Override
    public FluidPart fluids() {
        return null;
    }

    @Override
    public NetworkPart network() {
        return null;
    }

    @Override
    public PatternPart patternBuffer() {
        return this;
    }

    @Override
    public boolean isRecipeIsolated() {
        return true;
    }

    final class PatternSlot implements BufferedPattern {
        private final int index;
        final Map<AEKey, BigInteger> keys = new LinkedHashMap<>();

        @Nullable
        IPatternDetails details;

        ItemStack patternStack = ItemStack.EMPTY;

        private PatternSlot(int index) {
            this.index = index;
        }

        void add(AEKey key, long amount) {
            add(key, BigInteger.valueOf(amount));
        }

        void add(AEKey key, BigInteger amount) {
            if (amount.signum() > 0) {
                keys.merge(key, amount, BigInteger::add);
            }
        }

        private boolean returnAll(MEStorage storage) {
            Map<AEKey, Long> pending = new LinkedHashMap<>();
            for (Map.Entry<AEKey, BigInteger> entry : keys.entrySet()) {
                BigInteger amount = entry.getValue();
                if (amount.signum() <= 0) {
                    continue;
                }
                if (amount.compareTo(MAX_RETURN_AMOUNT) > 0) {
                    return false;
                }
                pending.put(entry.getKey(), amount.longValueExact());
            }
            for (Map.Entry<AEKey, Long> entry : pending.entrySet()) {
                long accepted = storage.insert(entry.getKey(), entry.getValue(), Actionable.SIMULATE, actionSource);
                if (accepted < entry.getValue()) {
                    return false;
                }
            }
            boolean changed = false;
            for (Map.Entry<AEKey, Long> entry : pending.entrySet()) {
                long inserted = storage.insert(entry.getKey(), entry.getValue(), Actionable.MODULATE, actionSource);
                if (inserted > 0) {
                    subtract(entry.getKey(), inserted);
                    changed = true;
                }
                if (inserted < entry.getValue()) {
                    break;
                }
            }
            return changed;
        }

        private void subtract(AEKey key, long amount) {
            keys.computeIfPresent(key, (ignored, stock) -> {
                BigInteger remaining = stock.subtract(BigInteger.valueOf(amount));
                return remaining.signum() > 0 ? remaining : null;
            });
        }

        @Override
        public boolean matchesOutputs(MultiblockRecipe recipe) {
            if (details == null) {
                return false;
            }
            for (appeng.api.stacks.GenericStack output : details.getOutputs()) {
                AEKey key = output.what();
                if (recipe.getItemOutputs().stream().noneMatch(item -> key.equals(AEItemKey.of(item.stack())))
                        && recipe.getFluidOutputs().stream()
                                .noneMatch(fluid -> key.equals(AEFluidKey.of(fluid.stack())))) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean consume(MultiblockRecipe recipe, int parallel, boolean simulate) {
            boolean matched = PartInventory.consumeBuffered(
                    recipe,
                    parallel,
                    keys,
                    catalystItems(),
                    catalystFluids(),
                    simulate,
                    (key, amount) -> keys.computeIfPresent(key, (ignored, stock) -> {
                        BigInteger remaining = stock.subtract(BigInteger.valueOf(amount));
                        return remaining.signum() > 0 ? remaining : null;
                    }));
            if (matched && !simulate) {
                if (keys.isEmpty()) {
                    onSlotEmptied(index);
                }
                markBufferChanged();
            }
            return matched;
        }

        @Override
        public int maxParallel(MultiblockRecipe recipe, int maximum) {
            return PartInventory.maxBufferedParallel(recipe, maximum, keys, catalystItems(), catalystFluids());
        }
    }
}
