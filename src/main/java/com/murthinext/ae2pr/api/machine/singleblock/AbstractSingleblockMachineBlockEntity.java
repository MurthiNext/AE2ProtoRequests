package com.murthinext.ae2pr.api.machine.singleblock;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.ISegmentedInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.orientation.BlockOrientation;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.blockentity.grid.AENetworkPowerBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.util.SettingsFrom;
import appeng.util.inv.AppEngInternalInventory;
import com.murthinext.ae2pr.api.machine.MachineTuningHook;
import com.murthinext.ae2pr.api.machine.side.SideConfig;
import com.murthinext.ae2pr.api.machine.side.SideMode;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractSingleblockMachineBlockEntity extends AENetworkPowerBlockEntity
        implements IUpgradeableObject {

    private static final int AUTO_TRANSFER_LIMIT = 64;
    private static final double ENERGY_EPSILON = 0.01;

    private static final String TAG_UPGRADES = "upgrades";
    private static final String TAG_SIDE_CONFIG = "sideConfig";

    private final int slotCount;
    private final int upgradeSlots;
    private final AppEngInternalInventory internalInventory;
    private final IUpgradeInventory upgrades;
    private final Map<Direction, InternalInventory> sidedInventories = new EnumMap<>(Direction.class);
    private final SideConfig sideConfig = new SideConfig();

    protected AbstractSingleblockMachineBlockEntity(
            SingleblockMachineDefinition<?> definition, BlockPos pos, BlockState state) {
        super(definition.blockEntityType(), pos, state);
        this.slotCount = definition.slots();
        this.upgradeSlots = definition.upgradeSlots();
        this.internalInventory = new AppEngInternalInventory(this, slotCount, 64);
        this.upgrades = upgradeSlots > 0
                ? UpgradeInventories.forMachine(definition.item(), upgradeSlots, this::onUpgradesChanged)
                : UpgradeInventories.empty();
        // 默认不耗待机电力、不占频道，仅作为网络上的用电节点
        getMainNode().setIdlePowerUsage(0);
        getMainNode().setFlags();
        setInternalMaxPower(definition.powerCapacity());
        setInternalPublicPowerStorage(true);
        setInternalPowerFlow(AccessRestriction.WRITE);

        for (Direction direction : Direction.values()) {
            this.sidedInventories.put(direction, new SidedExposedInventory(direction));
        }
    }

    public final int slotCount() {
        return slotCount;
    }

    public final int upgradeSlotCount() {
        return upgradeSlots;
    }

    // 参与外部物流的输入槽，模板槽之类不参与物流的槽位保持默认 false
    protected boolean isInputSlot(int slot) {
        return false;
    }

    protected boolean isOutputSlot(int slot) {
        return false;
    }

    protected boolean isValidForSlot(int slot, ItemStack stack) {
        return slot >= 0 && slot < slotCount && !isOutputSlot(slot);
    }

    public final boolean canInsert(int slot, ItemStack stack) {
        return isValidForSlot(slot, stack) && (!isInputSlot(slot) || acceptsInputs());
    }

    public boolean acceptsInputs() {
        return true;
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    public int getSpeedCardCount() {
        return getInstalledUpgrades(AEItems.SPEED_CARD);
    }

    public double getSpeedMultiplier() {
        return 1.0 + getSpeedCardCount() * MachineTuningHook.speedPerCard();
    }

    protected int scaledDuration(int baseTicks) {
        return MathUtils.scaledDuration(baseTicks, getSpeedMultiplier());
    }

    protected void onUpgradesChanged() {
        saveChanges();
        markForUpdate();
    }

    public SideConfig getSideConfig() {
        return sideConfig;
    }

    public boolean applySideConfigButton(int id) {
        if (!sideConfig.pressButton(id)) {
            return false;
        }
        saveChanges();
        markForUpdate();
        return true;
    }

    @Override
    public Component getDisplayName() {
        Component custom = getCustomName();
        if (custom != null && !custom.getString().isEmpty()) {
            return custom;
        }
        return getItemFromBlockEntity().getDescription();
    }

    public final void serverTick() {
        if (level == null || level.isClientSide) {
            return;
        }
        tickAutoTransfer();
        tickMachine();
    }

    protected abstract void tickMachine();

    private void tickAutoTransfer() {
        boolean push = sideConfig.isAutoPush();
        boolean pull = sideConfig.isAutoPull() && acceptsInputs();
        if (!pull && !push) {
            return;
        }
        BlockOrientation orientation = getOrientation();
        for (Direction dir : Direction.values()) {
            SideMode mode = sideConfig.get(orientation, dir);
            boolean doPush = push && mode.allowsExtract();
            boolean doPull = pull && mode.allowsInsert();
            if (!doPush && !doPull) {
                continue;
            }
            BlockEntity neighbour = level.getBlockEntity(worldPosition.relative(dir));
            if (neighbour == null) {
                continue;
            }
            IItemHandler handler = neighbour
                    .getCapability(ForgeCapabilities.ITEM_HANDLER, dir.getOpposite())
                    .orElse(null);
            if (handler == null) {
                continue;
            }
            boolean pushed = doPush && pushOutputs(handler);
            if (doPull && !pushed) {
                pullInputs(handler);
            }
        }
    }

    private boolean pushOutputs(IItemHandler target) {
        boolean moved = false;
        for (int slot = 0; slot < slotCount; slot++) {
            if (!isOutputSlot(slot)) {
                continue;
            }
            ItemStack output = internalInventory.getStackInSlot(slot);
            if (output.isEmpty()) {
                continue;
            }
            ItemStack toPush = output.copyWithCount(Math.min(output.getCount(), AUTO_TRANSFER_LIMIT));
            int leftover =
                    ItemHandlerHelper.insertItemStacked(target, toPush, false).getCount();
            int movedCount = toPush.getCount() - leftover;
            if (movedCount <= 0) {
                continue;
            }
            internalInventory.extractItem(slot, movedCount, false);
            moved = true;
        }
        return moved;
    }

    private void pullInputs(IItemHandler source) {
        int budget = AUTO_TRANSFER_LIMIT;
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            ItemStack available = source.extractItem(slot, budget, true);
            if (available.isEmpty()) {
                continue;
            }
            int accepted = available.getCount() - insertInputs(available, true).getCount();
            if (accepted <= 0) {
                continue;
            }
            ItemStack taken = source.extractItem(slot, accepted, false);
            if (taken.isEmpty()) {
                continue;
            }
            ItemStack leftover = insertInputs(taken, false);
            if (!leftover.isEmpty()) {
                ItemHandlerHelper.insertItemStacked(source, leftover, false);
            }
            budget -= taken.getCount() - leftover.getCount();
        }
    }

    private ItemStack insertInputs(ItemStack stack, boolean simulate) {
        ItemStack remaining = stack;
        for (int slot = 0; slot < slotCount; slot++) {
            if (!isInputSlot(slot) || !isValidForSlot(slot, remaining)) {
                continue;
            }
            remaining = internalInventory.insertItem(slot, remaining, simulate);
            if (remaining.isEmpty()) {
                break;
            }
        }
        return remaining;
    }

    protected boolean hasEnergy(double cost) {
        double amount = MathUtils.clamp(cost, 0.0D, (double) Long.MAX_VALUE);
        if (amount <= 0) {
            return true;
        }
        double fromSelf = extractAEPower(amount, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        if (amount - fromSelf <= ENERGY_EPSILON) {
            return true;
        }
        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            return false;
        }
        double fromGrid =
                grid.getEnergyService().extractAEPower(amount - fromSelf, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        return fromSelf + fromGrid >= amount - ENERGY_EPSILON;
    }

    protected boolean consumeEnergy(double cost) {
        double amount = MathUtils.clamp(cost, 0.0D, (double) Long.MAX_VALUE);
        if (amount <= 0) {
            return true;
        }
        double fromSelf = extractAEPower(amount, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        double fromGrid = 0;
        IGrid grid = null;
        if (amount - fromSelf > ENERGY_EPSILON) {
            grid = getMainNode().getGrid();
            if (grid == null) {
                return false;
            }
            fromGrid = grid.getEnergyService()
                    .extractAEPower(amount - fromSelf, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        }
        if (fromSelf + fromGrid < amount - ENERGY_EPSILON) {
            return false;
        }
        if (fromSelf > 0) {
            extractAEPower(fromSelf, Actionable.MODULATE, PowerMultiplier.CONFIG);
        }
        if (fromGrid > 0 && grid != null) {
            grid.getEnergyService().extractAEPower(fromGrid, Actionable.MODULATE, PowerMultiplier.CONFIG);
        }
        return true;
    }

    @Override
    public InternalInventory getInternalInventory() {
        return internalInventory;
    }

    @Override
    protected InternalInventory getExposedInventoryForSide(Direction side) {
        return sidedInventories.get(side);
    }

    @Nullable
    @Override
    public InternalInventory getSubInventory(ResourceLocation id) {
        if (id.equals(ISegmentedInventory.STORAGE)) {
            return internalInventory;
        }
        if (id.equals(ISegmentedInventory.UPGRADES)) {
            return upgrades;
        }
        return super.getSubInventory(id);
    }

    @Override
    public void onChangeInventory(InternalInventory inventory, int slot) {
        markForUpdate();
    }

    @Override
    protected void onOrientationChanged(BlockOrientation orientation) {
        super.onOrientationChanged(orientation);
        markForUpdate();
    }

    @Override
    public void exportSettings(SettingsFrom mode, CompoundTag output, @Nullable Player player) {
        super.exportSettings(mode, output, player);
        if (mode == SettingsFrom.MEMORY_CARD) {
            CompoundTag configTag = new CompoundTag();
            sideConfig.save(configTag);
            output.put(TAG_SIDE_CONFIG, configTag);
        }
        exportMachineSettings(mode, output, player);
    }

    @Override
    public void importSettings(SettingsFrom mode, CompoundTag input, @Nullable Player player) {
        super.importSettings(mode, input, player);
        if (mode == SettingsFrom.MEMORY_CARD && input.contains(TAG_SIDE_CONFIG, Tag.TAG_COMPOUND)) {
            sideConfig.load(input.getCompound(TAG_SIDE_CONFIG));
        }
        importMachineSettings(mode, input, player);
        saveChanges();
        markForUpdate();
    }

    protected void exportMachineSettings(SettingsFrom mode, CompoundTag output, @Nullable Player player) {}

    protected void importMachineSettings(SettingsFrom mode, CompoundTag input, @Nullable Player player) {}

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        for (ItemStack upgrade : upgrades) {
            if (!upgrade.isEmpty()) {
                drops.add(upgrade.copy());
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        upgrades.clear();
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        CompoundTag configTag = new CompoundTag();
        sideConfig.save(configTag);
        tag.put(TAG_SIDE_CONFIG, configTag);
        if (upgradeSlots > 0) {
            upgrades.writeToNBT(tag, TAG_UPGRADES);
        }
        saveMachineData(tag);
    }

    @Override
    public void loadTag(CompoundTag tag) {
        super.loadTag(tag);
        sideConfig.load(tag.contains(TAG_SIDE_CONFIG) ? tag.getCompound(TAG_SIDE_CONFIG) : new CompoundTag());
        if (upgradeSlots > 0) {
            upgrades.readFromNBT(tag, TAG_UPGRADES);
        }
        loadMachineData(tag);
    }

    protected void saveMachineData(CompoundTag tag) {}

    protected void loadMachineData(CompoundTag tag) {}

    @Override
    protected void writeToStream(FriendlyByteBuf data) {
        super.writeToStream(data);
        for (int slot = 0; slot < slotCount; slot++) {
            data.writeItem(internalInventory.getStackInSlot(slot));
        }
        sideConfig.writeToStream(data);
        writeMachineStream(data);
    }

    @Override
    protected boolean readFromStream(FriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        for (int slot = 0; slot < slotCount; slot++) {
            internalInventory.setItemDirect(slot, data.readItem());
        }
        sideConfig.readFromStream(data);
        readMachineStream(data);
        return changed;
    }

    protected void writeMachineStream(FriendlyByteBuf data) {}

    protected void readMachineStream(FriendlyByteBuf data) {}

    // 仅按面配置暴露输入/输出槽，避免模板槽干扰物流与样板供应器阻挡模式
    private final class SidedExposedInventory extends BaseInternalInventory {

        private final Direction side;

        private SidedExposedInventory(Direction side) {
            this.side = side;
        }

        private boolean exposed(int slot) {
            SideMode mode = sideConfig.get(getOrientation(), side);
            return (mode.allowsInsert() && isInputSlot(slot)) || (mode.allowsExtract() && isOutputSlot(slot));
        }

        private int machineSlot(int index) {
            int seen = 0;
            for (int slot = 0; slot < slotCount; slot++) {
                if (!exposed(slot)) {
                    continue;
                }
                if (seen == index) {
                    return slot;
                }
                seen++;
            }
            return -1;
        }

        @Override
        public int size() {
            int count = 0;
            for (int slot = 0; slot < slotCount; slot++) {
                if (exposed(slot)) {
                    count++;
                }
            }
            return count;
        }

        @Override
        public ItemStack getStackInSlot(int slotIndex) {
            int target = machineSlot(slotIndex);
            return target < 0 ? ItemStack.EMPTY : internalInventory.getStackInSlot(target);
        }

        @Override
        public void setItemDirect(int slotIndex, ItemStack stack) {
            int target = machineSlot(slotIndex);
            if (target >= 0) {
                internalInventory.setItemDirect(target, stack);
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            int target = machineSlot(slot);
            return target < 0 ? 0 : internalInventory.getSlotLimit(target);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            int target = machineSlot(slot);
            return target >= 0 && isInputSlot(target) && acceptsInputs() && isValidForSlot(target, stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int target = machineSlot(slot);
            if (target < 0 || !isInputSlot(target) || !acceptsInputs() || !isValidForSlot(target, stack)) {
                return stack;
            }
            return internalInventory.insertItem(target, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int target = machineSlot(slot);
            if (target < 0 || !isOutputSlot(target) || amount <= 0) {
                return ItemStack.EMPTY;
            }
            return internalInventory.extractItem(target, amount, simulate);
        }
    }
}
