package com.murthinext.ae2pr.api.machine.multiblock;

import appeng.api.upgrades.Upgrades;
import com.murthinext.ae2pr.api.machine.MachineStats;
import com.murthinext.ae2pr.api.machine.MachineStatsHook;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelStatus;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractMultiblockControllerMenu<T extends AbstractMultiblockControllerBlockEntity>
        extends AbstractContainerMenu {

    public static final int EXTRA_CONTENT_HEIGHT = 12;
    public static final PlayerInventoryLayout INVENTORY_LAYOUT = new PlayerInventoryLayout(
            PlayerInventoryLayout.STANDARD.x(),
            PlayerInventoryLayout.STANDARD.y() + EXTRA_CONTENT_HEIGHT,
            PlayerInventoryLayout.STANDARD.hotbarY() + EXTRA_CONTENT_HEIGHT);

    private static final int UPGRADE_X = 180;
    private static final int BASE_UPGRADE_Y = 4;
    private static final int UPGRADE_Y = 30;
    private static final int UPGRADE_STEP = 20;

    protected static final int DATA_FLAGS = 0;
    protected static final int DATA_ERROR = 1;
    protected static final int DATA_ELAPSED_LO = 2;
    protected static final int DATA_ELAPSED_HI = 3;
    protected static final int DATA_DURATION_LO = 4;
    protected static final int DATA_DURATION_HI = 5;
    protected static final int DATA_NETWORK_CONNECTED = 6;
    protected static final int DATA_POWER_0 = 7;
    protected static final int DATA_POWER_1 = 8;
    protected static final int DATA_POWER_2 = 9;
    protected static final int DATA_POWER_3 = 10;
    protected static final int DATA_PARALLEL_LO = 11;
    protected static final int DATA_PARALLEL_HI = 12;
    protected static final int DATA_ALLOCATED_CHANNELS = 13;
    protected static final int DATA_REQUIRED_CHANNELS_LO = 14;
    protected static final int DATA_REQUIRED_CHANNELS_HI = 15;
    protected static final int DATA_CHANNEL_CAPACITY = 16;
    private static final int DATA_CHANNEL_SUPPLY = 17;
    protected static final int DATA_COUNT = 18;

    private static final int FLAG_FORMED = 1;
    private static final int FLAG_RUNNING = 2;
    private static final int FLAG_PAUSED = 4;
    private static final int FLAG_BUSY = 8;
    private static final int FLAG_WORK_PAUSED = 16;
    private static final int FLAG_PAUSE_AFTER_ROUND = 32;
    public static final int BUTTON_WORK_SWITCH = 1;
    public static final int BUTTON_WORK_SWITCH_DELAYED = 2;

    public enum DisplayState {
        IDLE,
        RUNNING,
        PAUSED
    }

    protected final T controller;
    private final MultiblockMachineDefinition<T> definition;
    protected final boolean clientSide;
    private final SimpleContainerData data;
    private final int baseUpgradeSlots;
    private final int upgradeSlotStart;
    private final int extraSlotStart;
    private final int playerSlotFirst;
    private final Player owner;

    @Nullable
    private MachineStats machineStats;

    protected AbstractMultiblockControllerMenu(
            MultiblockMachineDefinition<T> definition,
            int id,
            Inventory playerInventory,
            @Nullable T controller,
            int extraDataSlots) {
        super(definition.menuType(), id);
        this.definition = definition;
        this.controller = controller;
        this.clientSide = playerInventory.player.level().isClientSide;
        this.owner = playerInventory.player;
        this.data = new SimpleContainerData(DATA_COUNT + extraDataSlots);
        int upgradeSlots = upgradeSlotCount();
        this.baseUpgradeSlots = hasBaseUpgradeSlot() ? 1 : 0;
        this.upgradeSlotStart = baseUpgradeSlots;
        this.extraSlotStart = upgradeSlotStart + upgradeSlots;
        this.playerSlotFirst = extraSlotStart + extraSlots();

        if (controller != null) {
            if (baseUpgradeSlots > 0) {
                addSlot(new SlotItemHandler(controller.getBaseUpgrade(), 0, UPGRADE_X, BASE_UPGRADE_Y));
            }
            if (upgradeSlots > 0) {
                IItemHandler upgrades = controller.getUpgrades().toItemHandler();
                int startY = baseUpgradeSlots > 0 ? UPGRADE_Y : BASE_UPGRADE_Y;
                for (int i = 0; i < upgradeSlots; i++) {
                    addSlot(new SlotItemHandler(upgrades, i, UPGRADE_X, startY + i * UPGRADE_STEP));
                }
            }
            addExtraSlots(controller);
        }
        inventoryLayout().forEachSlot((index, x, y) -> addSlot(new Slot(playerInventory, index, x, y)));
        addDataSlots(data);
    }

    public PlayerInventoryLayout inventoryLayout() {
        return INVENTORY_LAYOUT;
    }

    protected int upgradeSlotCount() {
        return definition.hasUpgradesTab() ? MultiblockMachineDefinition.UPGRADE_SLOTS : 0;
    }

    protected boolean hasBaseUpgradeSlot() {
        return definition.hasUpgradesTab();
    }

    public boolean isMachineUpgradeSlot(Slot slot) {
        return controller != null && slot.index >= 0 && slot.index < extraSlotStart;
    }

    protected Player owner() {
        return owner;
    }

    protected int extraSlots() {
        return 0;
    }

    protected void addExtraSlots(T controller) {}

    protected void writeExtraData(SimpleContainerData data) {}

    protected SimpleContainerData data() {
        return data;
    }

    // 写入一个跨越两个 16 位容器的整数
    protected static void setIntData(SimpleContainerData data, int index, int value) {
        data.set(index, value & 0xFFFF);
        data.set(index + 1, (value >>> 16) & 0xFFFF);
    }

    protected static int getIntData(SimpleContainerData data, int index) {
        return (data.get(index) & 0xFFFF) | ((data.get(index + 1) & 0xFFFF) << 16);
    }

    // 写入一个跨越四个 16 位容器的 64 位整数
    protected static void setLongData(SimpleContainerData data, int index, long value) {
        data.set(index, (int) (value & 0xFFFFL));
        data.set(index + 1, (int) ((value >>> 16) & 0xFFFFL));
        data.set(index + 2, (int) ((value >>> 32) & 0xFFFFL));
        data.set(index + 3, (int) ((value >>> 48) & 0xFFFFL));
    }

    protected static long getLongData(SimpleContainerData data, int index) {
        return (data.get(index) & 0xFFFFL)
                | ((data.get(index + 1) & 0xFFFFL) << 16)
                | ((data.get(index + 2) & 0xFFFFL) << 32)
                | ((data.get(index + 3) & 0xFFFFL) << 48);
    }

    @Override
    public void broadcastChanges() {
        if (!clientSide && controller != null) {
            data.set(
                    DATA_FLAGS,
                    (controller.isFormed() ? FLAG_FORMED : 0)
                            | (controller.isRunning() ? FLAG_RUNNING : 0)
                            | (controller.isPaused() ? FLAG_PAUSED : 0)
                            | (controller.isBusy() ? FLAG_BUSY : 0)
                            | (controller.isWorkPaused() ? FLAG_WORK_PAUSED : 0)
                            | (controller.isPauseAfterRound() ? FLAG_PAUSE_AFTER_ROUND : 0));
            data.set(DATA_ERROR, controller.getError().ordinal());
            setIntData(data, DATA_ELAPSED_LO, controller.getJobElapsed());
            setIntData(data, DATA_DURATION_LO, controller.getJobDuration());
            data.set(DATA_NETWORK_CONNECTED, controller.isNetworkConnected() ? 1 : 0);
            ChannelStatus channels = controller.getChannelStatus();
            data.set(DATA_ALLOCATED_CHANNELS, channels.allocated());
            setIntData(data, DATA_REQUIRED_CHANNELS_LO, channels.required());
            data.set(DATA_CHANNEL_CAPACITY, channels.capacity());
            data.set(DATA_CHANNEL_SUPPLY, channels.supply().id());
            long power = Math.round(MathUtils.clamp(controller.getNetworkStoredPower(), 0.0D, (double) Long.MAX_VALUE));
            setLongData(data, DATA_POWER_0, power);
            setIntData(data, DATA_PARALLEL_LO, controller.maxParallel());
            writeExtraData(data);
            if (!definition.isAllDataDisabled() && owner instanceof ServerPlayer player) {
                MachineStats current = controller.getMachineStats();
                if (!current.equals(machineStats)) {
                    machineStats = current;
                    MachineStatsHook.send(player, containerId, current);
                }
            }
        }
        super.broadcastChanges();
    }

    public boolean isFormed() {
        return (data.get(DATA_FLAGS) & FLAG_FORMED) != 0;
    }

    public boolean isRunning() {
        return (data.get(DATA_FLAGS) & FLAG_RUNNING) != 0;
    }

    public boolean isPaused() {
        return (data.get(DATA_FLAGS) & FLAG_PAUSED) != 0;
    }

    public boolean isBusy() {
        return (data.get(DATA_FLAGS) & FLAG_BUSY) != 0;
    }

    public boolean isWorkPaused() {
        return (data.get(DATA_FLAGS) & FLAG_WORK_PAUSED) != 0;
    }

    public boolean isPauseAfterRound() {
        return (data.get(DATA_FLAGS) & FLAG_PAUSE_AFTER_ROUND) != 0;
    }

    public DisplayState getDisplayState() {
        if (isRunning()) {
            return DisplayState.RUNNING;
        }
        return isPaused() ? DisplayState.PAUSED : DisplayState.IDLE;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_WORK_SWITCH && id != BUTTON_WORK_SWITCH_DELAYED) {
            return false;
        }
        if (controller == null
                || !stillValid(player)
                || !controller.pressWorkSwitch(id == BUTTON_WORK_SWITCH_DELAYED)) {
            return false;
        }
        broadcastChanges();
        return true;
    }

    // 客户端侧的错误状态，越界值统一视为 NONE
    public AbstractMultiblockControllerBlockEntity.Error getError() {
        AbstractMultiblockControllerBlockEntity.Error[] values = AbstractMultiblockControllerBlockEntity.Error.values();
        int ordinal = data.get(DATA_ERROR);
        return ordinal >= 0 && ordinal < values.length
                ? values[ordinal]
                : AbstractMultiblockControllerBlockEntity.Error.NONE;
    }

    public int getJobElapsed() {
        return getIntData(data, DATA_ELAPSED_LO);
    }

    public int getJobDuration() {
        return getIntData(data, DATA_DURATION_LO);
    }

    public boolean isNetworkConnected() {
        return (data.get(DATA_NETWORK_CONNECTED) & 1) != 0;
    }

    public int getAllocatedChannels() {
        return data.get(DATA_ALLOCATED_CHANNELS);
    }

    public int getRequiredChannels() {
        return getIntData(data, DATA_REQUIRED_CHANNELS_LO);
    }

    public int getChannelCapacity() {
        return data.get(DATA_CHANNEL_CAPACITY);
    }

    public ChannelStatus.Supply getChannelSupply() {
        return ChannelStatus.Supply.byId(data.get(DATA_CHANNEL_SUPPLY));
    }

    public long getNetworkStoredPower() {
        return getLongData(data, DATA_POWER_0);
    }

    public int getMaxParallel() {
        return getIntData(data, DATA_PARALLEL_LO);
    }

    @Nullable
    public MachineStats getMachineStats() {
        return machineStats;
    }

    public void setMachineStats(MachineStats stats) {
        if (clientSide) {
            machineStats = stats;
        }
    }

    public MultiblockMachineDefinition<T> definition() {
        return definition;
    }

    public boolean hasModeSwitch() {
        return false;
    }

    public int modeSwitchButtonId() {
        return -1;
    }

    @Nullable
    public MultiblockMode getMode() {
        return null;
    }

    public ItemStack getJobItem() {
        return controller != null ? controller.getJobItem() : ItemStack.EMPTY;
    }

    public FluidStack getJobFluid() {
        return controller != null ? controller.getJobFluid() : FluidStack.EMPTY;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < playerSlotFirst) {
            if (!moveItemStackTo(stack, playerSlotFirst, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof BaseUpgradeCard) {
            if (baseUpgradeSlots == 0 || !moveItemStackTo(stack, 0, baseUpgradeSlots, false)) {
                return ItemStack.EMPTY;
            }
        } else if (upgradeSlotStart < extraSlotStart
                && Upgrades.isUpgradeCardItem(stack)
                && moveItemStackTo(stack, upgradeSlotStart, extraSlotStart, false)) {
            // 已移入公式升级槽
        } else if (extraSlotStart >= playerSlotFirst
                || !moveItemStackTo(stack, extraSlotStart, playerSlotFirst, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return controller != null
                && !controller.isRemoved()
                && controller.getLevel() == player.level()
                && player.level().getBlockEntity(controller.getBlockPos()) == controller
                && player.distanceToSqr(controller.getBlockPos().getCenter()) <= 64.0;
    }

    @Nullable
    protected static <C extends AbstractMultiblockControllerBlockEntity> C readController(
            Player player, FriendlyByteBuf buffer, MultiblockMachineDefinition<C> definition) {
        BlockEntity blockEntity = player.level().getBlockEntity(buffer.readBlockPos());
        return definition.controller(blockEntity);
    }
}
