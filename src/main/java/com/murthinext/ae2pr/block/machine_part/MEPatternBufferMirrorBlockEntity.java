package com.murthinext.ae2pr.block.machine_part;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.stacks.KeyCounter;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public final class MEPatternBufferMirrorBlockEntity extends AbstractPatternBufferBlockEntity {

    private static final int SYNC_CHECK_INTERVAL = 20;

    private static final String MASTER = "master";
    private static final String MIRRORED_PATTERNS = "mirrored_patterns";
    private static final String MIRRORED_SHARED_ITEMS = "mirrored_shared_items";
    private static final String MIRRORED_SHARED_FLUIDS = "mirrored_shared_fluids";

    private final ItemStackHandler mirroredPatterns = new ItemStackHandler(SIZE);
    private final ItemStackHandler mirroredSharedItems = new ItemStackHandler(SHARED_SIZE);
    private final List<FluidTank> mirroredSharedFluids = new ArrayList<>(SHARED_SIZE);
    private final @Nullable IPatternDetails[] mirroredDetails = new IPatternDetails[SIZE];

    @Nullable
    private GlobalPos masterPos;

    private long lastSyncedVersion = -1L;
    private boolean lastAdvertisedOnline;
    private boolean registeredInIndex;
    private int tickCounter;

    public MEPatternBufferMirrorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ME_PATTERN_BUFFER_MIRROR.get(), pos, state);
        for (int i = 0; i < SHARED_SIZE; i++) {
            mirroredSharedFluids.add(new FluidTank(SHARED_TANK_CAPACITY));
        }
    }

    public boolean hasBinding() {
        return masterPos != null;
    }

    @Nullable
    public GlobalPos boundMasterPos() {
        return masterPos;
    }

    public boolean isMasterLoaded() {
        return resolveLoadedMaster() != null;
    }

    public boolean isMirrorOnline() {
        return isOnline();
    }

    boolean bindTo(GlobalPos target) {
        if (level == null || level.isClientSide) {
            return false;
        }
        if (target.equals(globalPos())) {
            return false;
        }
        if (!Objects.equals(masterPos, target)) {
            unregisterFromIndex();
            masterPos = target;
            registerInIndex();
        }
        lastSyncedVersion = -1L;
        MEPatternBufferBlockEntity master = resolveLoadedMaster();
        if (master != null) {
            syncFromMaster(master, true);
        } else {
            markBufferChanged();
            refreshOnlineAdvertisement(true);
        }
        return true;
    }

    boolean unbind() {
        if (masterPos == null) {
            return false;
        }
        unregisterFromIndex();
        masterPos = null;
        lastSyncedVersion = -1L;
        clearMirroredSnapshot();
        markBufferChanged();
        refreshOnlineAdvertisement(true);
        return true;
    }

    void serverTick() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (++tickCounter < SYNC_CHECK_INTERVAL) {
            return;
        }
        tickCounter = 0;
        if (masterPos == null) {
            refreshOnlineAdvertisement(false);
            return;
        }
        MasterLookup lookup = lookupMaster();
        if (lookup.missing()) {
            unbind();
            return;
        }
        if (lookup.master() != null && lookup.master().syncVersion() != lastSyncedVersion) {
            syncFromMaster(lookup.master(), false);
        }
        refreshOnlineAdvertisement(false);
    }

    void syncFromMaster(MEPatternBufferBlockEntity master, boolean forceRefresh) {
        if (level == null || level.isClientSide) {
            return;
        }
        if (!forceRefresh && master.syncVersion() == lastSyncedVersion) {
            refreshOnlineAdvertisement(false);
            return;
        }
        boolean patternsChanged = false;
        boolean contentChanged = false;

        ItemStackHandler sourcePatterns = master.patterns();
        for (int i = 0; i < SIZE; i++) {
            ItemStack desired = sourcePatterns.getStackInSlot(i);
            ItemStack current = mirroredPatterns.getStackInSlot(i);
            if (!sameStack(desired, current)) {
                mirroredPatterns.setStackInSlot(i, desired.isEmpty() ? ItemStack.EMPTY : desired.copy());
                patternsChanged = true;
                contentChanged = true;
            }
            IPatternDetails decoded = decode(mirroredPatterns.getStackInSlot(i));
            if (!Objects.equals(mirroredDetails[i], decoded)) {
                mirroredDetails[i] = decoded;
                patternsChanged = true;
            }
            if (buffers[i].keys.isEmpty()) {
                buffers[i].details = decoded;
                buffers[i].patternStack = ItemStack.EMPTY;
            }
        }

        ItemStackHandler sourceSharedItems = master.sharedItems();
        for (int i = 0; i < SHARED_SIZE; i++) {
            ItemStack desired = sourceSharedItems.getStackInSlot(i);
            ItemStack current = mirroredSharedItems.getStackInSlot(i);
            if (!sameStack(desired, current)) {
                mirroredSharedItems.setStackInSlot(i, desired.isEmpty() ? ItemStack.EMPTY : desired.copy());
                contentChanged = true;
            }
        }

        for (int i = 0; i < SHARED_SIZE; i++) {
            FluidStack desired = master.sharedTank(i).getFluid();
            FluidStack current = mirroredSharedFluids.get(i).getFluid();
            if (!desired.isFluidStackIdentical(current)) {
                mirroredSharedFluids.get(i).setFluid(desired.isEmpty() ? FluidStack.EMPTY : desired.copy());
                contentChanged = true;
            }
        }

        lastSyncedVersion = master.syncVersion();
        if (contentChanged) {
            markBufferChanged();
        }
        refreshOnlineAdvertisement(patternsChanged || forceRefresh);
    }

    void onMasterOnlineStateChanged() {
        refreshOnlineAdvertisement(true);
    }

    void onMasterDestroyed() {
        unbind();
    }

    private void clearMirroredSnapshot() {
        for (int i = 0; i < SIZE; i++) {
            mirroredPatterns.setStackInSlot(i, ItemStack.EMPTY);
            mirroredDetails[i] = null;
            if (buffers[i].keys.isEmpty()) {
                buffers[i].details = null;
                buffers[i].patternStack = ItemStack.EMPTY;
            }
        }
        for (int i = 0; i < SHARED_SIZE; i++) {
            mirroredSharedItems.setStackInSlot(i, ItemStack.EMPTY);
            mirroredSharedFluids.get(i).setFluid(FluidStack.EMPTY);
        }
    }

    private void refreshOnlineAdvertisement(boolean force) {
        boolean nowOnline = isOnline();
        if (force || nowOnline != lastAdvertisedOnline) {
            lastAdvertisedOnline = nowOnline;
            channelRequest.refreshServices();
        }
    }

    @Nullable
    private MEPatternBufferBlockEntity resolveLoadedMaster() {
        return lookupMaster().master();
    }

    private MasterLookup lookupMaster() {
        if (masterPos == null || !(level instanceof ServerLevel serverLevel)) {
            return MasterLookup.UNLOADED;
        }
        ServerLevel targetLevel = serverLevel.dimension().equals(masterPos.dimension())
                ? serverLevel
                : serverLevel.getServer().getLevel(masterPos.dimension());
        if (targetLevel == null || !targetLevel.isLoaded(masterPos.pos())) {
            return MasterLookup.UNLOADED;
        }
        BlockEntity entity = targetLevel.getBlockEntity(masterPos.pos());
        if (entity instanceof MEPatternBufferBlockEntity master && !master.isRemoved()) {
            return new MasterLookup(master, false);
        }
        return MasterLookup.MISSING;
    }

    @Override
    boolean isOnline() {
        if (!isLocalOnline() || masterPos == null) {
            return false;
        }
        MEPatternBufferBlockEntity master = resolveLoadedMaster();
        if (master == null || !master.isOnline()) {
            return false;
        }
        IGrid myGrid = networkGrid();
        return myGrid != null && myGrid == master.networkGrid();
    }

    @Override
    int menuOnlineStatus() {
        if (masterPos == null) {
            return STATUS_UNBOUND;
        }
        return isOnline() ? STATUS_ONLINE : STATUS_OFFLINE;
    }

    @Override
    boolean isMirrorMenu() {
        return true;
    }

    @Override
    @Nullable
    GlobalPos menuBoundMaster() {
        return masterPos;
    }

    @Override
    ItemStackHandler menuPatterns() {
        return mirroredPatterns;
    }

    @Override
    ItemStackHandler menuSharedItems() {
        return mirroredSharedItems;
    }

    @Override
    FluidStack menuSharedFluid(int slot) {
        MEPatternBufferBlockEntity master = resolveLoadedMaster();
        if (master != null) {
            return master.sharedTank(slot).getFluid();
        }
        return mirroredSharedFluids.get(slot).getFluid();
    }

    @Override
    IItemHandler catalystItems() {
        MEPatternBufferBlockEntity master = resolveLoadedMaster();
        return master != null ? master.sharedItems() : mirroredSharedItems;
    }

    @Override
    List<FluidTank> catalystFluids() {
        MEPatternBufferBlockEntity master = resolveLoadedMaster();
        return master != null ? master.sharedFluids() : mirroredSharedFluids;
    }

    @Override
    int findReceivableSlot(int preferredSlot, IPatternDetails baseDetails) {
        if (canSlotReceive(preferredSlot, baseDetails)) {
            return preferredSlot;
        }
        for (int i = 0; i < SIZE; i++) {
            if (i != preferredSlot && canSlotReceive(i, baseDetails)) {
                return i;
            }
        }
        return -1;
    }

    private boolean canSlotReceive(int slotIndex, IPatternDetails baseDetails) {
        if (slotIndex < 0 || slotIndex >= SIZE || !baseDetails.equals(mirroredDetails[slotIndex])) {
            return false;
        }
        PatternSlot slot = buffers[slotIndex];
        return slot.keys.isEmpty() || baseDetails.equals(slot.details);
    }

    @Override
    void onSlotEmptied(int index) {
        buffers[index].details = mirroredDetails[index];
        buffers[index].patternStack = ItemStack.EMPTY;
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        if (!isOnline()) {
            return List.of();
        }
        Set<IPatternDetails> available = new LinkedHashSet<>();
        for (IPatternDetails details : mirroredDetails) {
            if (details != null) {
                available.add(details);
            }
        }
        return List.copyOf(available);
    }

    @Override
    public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
        MEPatternBufferBlockEntity master = resolveLoadedMaster();
        if (master == null || !isOnline()) {
            return false;
        }
        return PatternBufferDispatcher.dispatch(master, details, inputs, networkGrid());
    }

    private void registerInIndex() {
        if (level != null && !level.isClientSide && masterPos != null && !registeredInIndex) {
            PatternBufferMirrorRegistry.register(masterPos, this);
            registeredInIndex = true;
        }
    }

    void unregisterFromIndex() {
        if (registeredInIndex && masterPos != null) {
            PatternBufferMirrorRegistry.unregister(masterPos, this);
            registeredInIndex = false;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            for (int i = 0; i < SIZE; i++) {
                mirroredDetails[i] = decode(mirroredPatterns.getStackInSlot(i));
                if (!buffers[i].keys.isEmpty()) {
                    IPatternDetails saved = decode(buffers[i].patternStack);
                    buffers[i].details = saved != null ? saved : mirroredDetails[i];
                } else {
                    buffers[i].details = mirroredDetails[i];
                }
            }
            registerInIndex();
            MEPatternBufferBlockEntity master = resolveLoadedMaster();
            if (master != null) {
                syncFromMaster(master, true);
            } else {
                refreshOnlineAdvertisement(true);
            }
        }
    }

    @Override
    public void onChunkUnloaded() {
        unregisterFromIndex();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        unregisterFromIndex();
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (masterPos != null) {
            CompoundTag masterTag = new CompoundTag();
            PatternBufferLink.writeGlobalPos(masterTag, masterPos);
            tag.put(MASTER, masterTag);
            tag.put(MIRRORED_PATTERNS, mirroredPatterns.serializeNBT());
            tag.put(MIRRORED_SHARED_ITEMS, mirroredSharedItems.serializeNBT());
            if (mirroredSharedFluids.stream().anyMatch(tank -> !tank.isEmpty())) {
                ListTag fluids = new ListTag();
                for (FluidTank tank : mirroredSharedFluids) {
                    fluids.add(tank.writeToNBT(new CompoundTag()));
                }
                tag.put(MIRRORED_SHARED_FLUIDS, fluids);
            }
        }
        saveBuffers(tag, true);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        unregisterFromIndex();
        masterPos = tag.contains(MASTER, Tag.TAG_COMPOUND)
                ? PatternBufferLink.readGlobalPos(tag.getCompound(MASTER))
                : null;
        if (masterPos != null) {
            loadItems(tag, MIRRORED_PATTERNS, mirroredPatterns);
            loadItems(tag, MIRRORED_SHARED_ITEMS, mirroredSharedItems);
            ListTag fluids = tag.getList(MIRRORED_SHARED_FLUIDS, Tag.TAG_COMPOUND);
            for (int i = 0; i < SHARED_SIZE; i++) {
                mirroredSharedFluids.get(i).setFluid(FluidStack.loadFluidStackFromNBT(fluids.getCompound(i)));
            }
        } else {
            clearMirroredSnapshot();
        }
        loadBuffers(tag, true);
    }

    private static boolean sameStack(ItemStack left, ItemStack right) {
        if (left.isEmpty() && right.isEmpty()) {
            return true;
        }
        return left.getCount() == right.getCount() && ItemStack.isSameItemSameTags(left, right);
    }

    private record MasterLookup(@Nullable MEPatternBufferBlockEntity master, boolean missing) {
        private static final MasterLookup UNLOADED = new MasterLookup(null, false);
        private static final MasterLookup MISSING = new MasterLookup(null, true);
    }
}
