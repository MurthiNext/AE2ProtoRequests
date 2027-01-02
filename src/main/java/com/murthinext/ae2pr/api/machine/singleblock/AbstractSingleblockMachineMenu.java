package com.murthinext.ae2pr.api.machine.singleblock;

import appeng.api.upgrades.Upgrades;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.side.SideConfig;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractSingleblockMachineMenu<E extends AbstractSingleblockMachineBlockEntity>
        extends AbstractContainerMenu {

    protected static final int UPGRADE_X = 180;
    protected static final int UPGRADE_Y = 4;
    protected static final int UPGRADE_STEP = 20;

    public static final int BUTTON_WORK_SWITCH = 16;
    public static final int BUTTON_WORK_SWITCH_DELAYED = 17;
    public static final int BUTTON_CYCLE_REDSTONE = 18;
    protected static final int CUSTOM_BUTTON_START = 32;

    @Nullable
    protected final E machine;

    private final MachineDefinition<E> definition;
    private final int upgradeSlotStart;
    private final int upgradeSlots;
    private final int playerSlotStart;

    protected AbstractSingleblockMachineMenu(
            MachineDefinition<E> definition, int id, Inventory playerInventory, @Nullable E machine) {
        super(definition.menuType(), id);
        this.definition = definition;
        this.machine = machine;
        this.upgradeSlotStart = machine == null ? 0 : machine.slotCount();
        this.upgradeSlots = machine == null ? 0 : machine.upgradeSlotCount();
        this.playerSlotStart = upgradeSlotStart + upgradeSlots;

        if (machine != null) {
            addMachineSlots(machine);
            IItemHandler upgrades = machine.getUpgrades().toItemHandler();
            for (int i = 0; i < upgradeSlots; i++) {
                addSlot(new SlotItemHandler(upgrades, i, UPGRADE_X, UPGRADE_Y + i * UPGRADE_STEP));
            }
        }
        PlayerInventoryLayout.STANDARD.forEachSlot((index, x, y) -> addSlot(new Slot(playerInventory, index, x, y)));
    }

    protected abstract void addMachineSlots(E machine);

    @Nullable
    public E getMachine() {
        return machine;
    }

    public MachineDefinition<E> definition() {
        return definition;
    }

    public int upgradeSlotCount() {
        return upgradeSlots;
    }

    protected final Slot machineSlot(E machine, int slot, int x, int y) {
        return new SlotItemHandler(machine.getInternalInventory().toItemHandler(), slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return machine.canInsert(slot, stack);
            }
        };
    }

    protected final Slot outputSlot(E machine, int slot, int x, int y) {
        return new SlotItemHandler(machine.getInternalInventory().toItemHandler(), slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    protected boolean moveToMachine(ItemStack stack) {
        return moveItemStackTo(stack, 0, upgradeSlotStart, false);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < playerSlotStart) {
            moved = moveItemStackTo(stack, playerSlotStart, playerSlotStart + PlayerInventoryLayout.SLOT_COUNT, true);
        } else if (upgradeSlots > 0 && Upgrades.isUpgradeCardItem(stack)) {
            moved = moveItemStackTo(stack, upgradeSlotStart, playerSlotStart, false);
        } else {
            moved = moveToMachine(stack);
        }
        if (!moved) {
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
        return machine != null
                && !machine.isRemoved()
                && machine.getLevel() == player.level()
                && player.distanceToSqr(Vec3.atCenterOf(machine.getBlockPos())) <= 64.0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (machine == null || !stillValid(player)) {
            return false;
        }
        if (id == BUTTON_WORK_SWITCH || id == BUTTON_WORK_SWITCH_DELAYED) {
            return machine.pressWorkSwitch(id == BUTTON_WORK_SWITCH_DELAYED);
        }
        if (id == BUTTON_CYCLE_REDSTONE) {
            return machine.cycleRedstoneMode();
        }
        return machine.applySideConfigButton(id);
    }

    public SideConfig getSideConfig() {
        return machine != null ? machine.getSideConfig() : new SideConfig();
    }

    @Nullable
    protected static <E extends AbstractSingleblockMachineBlockEntity> E readMachine(
            Player player, FriendlyByteBuf buffer, MachineDefinition<E> definition) {
        BlockEntity entity = player.level().getBlockEntity(buffer.readBlockPos());
        return definition.controller(entity);
    }
}
