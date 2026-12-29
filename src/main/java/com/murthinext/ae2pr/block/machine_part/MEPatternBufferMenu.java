package com.murthinext.ae2pr.block.machine_part;

import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.COLUMNS;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.ROWS;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.SHARED_COLUMNS;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.SHARED_SIZE;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.SHARED_TANK_CAPACITY;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.SIZE;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.STATUS_ONLINE;
import static com.murthinext.ae2pr.block.machine_part.AbstractPatternBufferBlockEntity.STATUS_UNBOUND;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import com.murthinext.ae2pr.block.machine_part.network.PatternBufferFluidPacket;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.fluids.FluidActionResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.Nullable;

public final class MEPatternBufferMenu extends AbstractContainerMenu {

    public static final MenuType<MEPatternBufferMenu> TYPE = IForgeMenuType.create((id, inventory, data) -> {
        BlockPos pos = data.readBlockPos();
        boolean mirror = data.readBoolean();
        GlobalPos boundMaster = PatternBufferLink.readFromBuf(data);
        return new MEPatternBufferMenu(id, inventory, pos, null, mirror, boundMaster);
    });

    static final int PANEL_CLOSED = 0;
    static final int ITEM_PANEL = 1;
    static final int FLUID_PANEL = 2;
    static final int FLUID_CLICK_START = FLUID_PANEL + 1;
    static final int RETURN_TO_NETWORK = FLUID_CLICK_START + SHARED_SIZE * 2;

    private static final int SLOT_SIZE = PlayerInventoryLayout.SLOT_SIZE;
    private static final int FIRST_X = PlayerInventoryLayout.STANDARD.x();
    private static final int CONTENT_TOP = 23;
    private static final int CONTENT_BOTTOM = PlayerInventoryLayout.STANDARD.y() - 3;
    // 槽位在标题分隔线与背包分隔线之间居中
    private static final int FIRST_Y = CONTENT_TOP + (CONTENT_BOTTOM - CONTENT_TOP - ROWS * SLOT_SIZE) / 2;
    private static final int SHARED_GRID_TOP = 18;
    static final int SHARED_PANEL_WIDTH = 82;
    static final int SHARED_PANEL_HEIGHT = SHARED_GRID_TOP + SHARED_COLUMNS * SLOT_SIZE + 6;
    static final int SHARED_PANEL_X = -SHARED_PANEL_WIDTH - 24;
    static final int SHARED_PANEL_Y = PlayerInventoryLayout.STANDARD.y();

    static final int PLAYER_SLOTS_START = SIZE + SHARED_SIZE;
    private static final int STATUS_DATA = ROWS;
    private static final int PANEL_DATA = ROWS + 1;
    private static final int CAN_RETURN_DATA = ROWS + 2;

    private final BlockPos pos;
    private final Player owner;
    private final boolean mirror;

    @Nullable
    private final AbstractPatternBufferBlockEntity buffer;

    @Nullable
    private final GlobalPos boundMaster;

    private final SimpleContainerData state = new SimpleContainerData(CAN_RETURN_DATA + 1);
    private final FluidStack[] fluids = new FluidStack[SHARED_SIZE];

    MEPatternBufferMenu(int id, Inventory inventory, BlockPos pos, AbstractPatternBufferBlockEntity buffer) {
        this(id, inventory, pos, buffer, buffer.isMirrorMenu(), buffer.menuBoundMaster());
    }

    private MEPatternBufferMenu(
            int id,
            Inventory inventory,
            BlockPos pos,
            @Nullable AbstractPatternBufferBlockEntity buffer,
            boolean mirror,
            @Nullable GlobalPos boundMaster) {
        super(TYPE, id);
        this.pos = pos;
        this.owner = inventory.player;
        this.buffer = buffer;
        this.mirror = mirror;
        this.boundMaster = boundMaster;
        Arrays.fill(fluids, FluidStack.EMPTY);
        ItemStackHandler patterns = buffer == null ? new ItemStackHandler(SIZE) : buffer.menuPatterns();
        for (int i = 0; i < SIZE; i++) {
            addSlot(new BufferSlot(
                    patterns, i, FIRST_X + i % COLUMNS * SLOT_SIZE, FIRST_Y + i / COLUMNS * SLOT_SIZE, false));
        }
        ItemStackHandler sharedItems = buffer == null ? new ItemStackHandler(SHARED_SIZE) : buffer.menuSharedItems();
        for (int i = 0; i < SHARED_SIZE; i++) {
            addSlot(new BufferSlot(sharedItems, i, sharedX(i), sharedY(i), true));
        }
        PlayerInventoryLayout.STANDARD.forEachSlot((index, x, y) -> addSlot(new Slot(inventory, index, x, y)));
        addDataSlots(state);
    }

    static void writeOpenData(FriendlyByteBuf buf, BlockPos pos, AbstractPatternBufferBlockEntity buffer) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(buffer.isMirrorMenu());
        PatternBufferLink.writeToBuf(buf, buffer.menuBoundMaster());
    }

    boolean isMirror() {
        return mirror;
    }

    @Nullable
    GlobalPos boundMaster() {
        return buffer != null ? buffer.menuBoundMaster() : boundMaster;
    }

    boolean isLocked(int slot) {
        return buffer == null ? (state.get(slot / COLUMNS) & (1 << (slot % COLUMNS))) != 0 : buffer.isLocked(slot);
    }

    int onlineStatus() {
        return buffer == null ? state.get(STATUS_DATA) : buffer.menuOnlineStatus();
    }

    boolean isOnline() {
        return onlineStatus() == STATUS_ONLINE;
    }

    boolean isUnbound() {
        return onlineStatus() == STATUS_UNBOUND;
    }

    boolean canReturnToNetwork() {
        return buffer == null ? state.get(CAN_RETURN_DATA) != 0 : buffer.canReturnToNetwork();
    }

    boolean hasBufferedContent() {
        for (int i = 0; i < SIZE; i++) {
            if (isLocked(i)) {
                return true;
            }
        }
        return false;
    }

    int activePanel() {
        return state.get(PANEL_DATA);
    }

    static int sharedX(int slot) {
        return SHARED_PANEL_X
                + (SHARED_PANEL_WIDTH - SHARED_COLUMNS * SLOT_SIZE) / 2
                + 1
                + slot % SHARED_COLUMNS * SLOT_SIZE;
    }

    static int sharedY(int slot) {
        return SHARED_PANEL_Y + SHARED_GRID_TOP + 1 + slot / SHARED_COLUMNS * SLOT_SIZE;
    }

    FluidStack sharedFluid(int slot) {
        return fluids[slot];
    }

    public void applyFluidSync(int slot, FluidStack fluid) {
        if (buffer == null && slot >= 0 && slot < SHARED_SIZE) {
            fluids[slot] = fluid;
        }
    }

    @Override
    public void broadcastChanges() {
        if (buffer != null) {
            for (int row = 0; row < ROWS; row++) {
                int locked = 0;
                for (int column = 0; column < COLUMNS; column++) {
                    if (buffer.isLocked(row * COLUMNS + column)) {
                        locked |= 1 << column;
                    }
                }
                state.set(row, locked);
            }
            state.set(STATUS_DATA, buffer.menuOnlineStatus());
            state.set(CAN_RETURN_DATA, buffer.canReturnToNetwork() ? 1 : 0);
        }
        super.broadcastChanges();
        if (buffer != null && owner instanceof ServerPlayer player && activePanel() == FLUID_PANEL) {
            for (int i = 0; i < SHARED_SIZE; i++) {
                FluidStack current = buffer.menuSharedFluid(i);
                if (!current.isFluidStackIdentical(fluids[i])) {
                    fluids[i] = current.copy();
                    ModNetwork.sendToPlayer(player, new PatternBufferFluidPacket(containerId, i, fluids[i]));
                }
            }
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (buffer == null) {
            return false;
        }
        if (id >= PANEL_CLOSED && id <= FLUID_PANEL) {
            resetQuickCraft();
            state.set(PANEL_DATA, id);
            return true;
        }
        if (id == RETURN_TO_NETWORK) {
            return buffer.returnBufferedToNetwork();
        }
        if (mirror) {
            return false;
        }
        int click = id - FLUID_CLICK_START;
        if (activePanel() != FLUID_PANEL
                || click < 0
                || click >= SHARED_SIZE * 2
                || getCarried().isEmpty()) {
            return false;
        }
        FluidTank tank = buffer.editableSharedTank(click / 2);
        if (tank == null) {
            return false;
        }
        PlayerMainInvWrapper inventory = new PlayerMainInvWrapper(player.getInventory());
        FluidActionResult result = click % 2 == 0
                ? FluidUtil.tryFillContainerAndStow(getCarried(), tank, inventory, SHARED_TANK_CAPACITY, null, true)
                : FluidUtil.tryEmptyContainerAndStow(getCarried(), tank, inventory, SHARED_TANK_CAPACITY, null, true);
        if (result.isSuccess()) {
            setCarried(result.getResult());
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return buffer == null
                || (!buffer.isRemoved()
                        && ContainerLevelAccess.create(player.level(), pos)
                                .evaluate(
                                        (level, at) -> level.getBlockEntity(at) == buffer
                                                && player.distanceToSqr(
                                                                at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5)
                                                        <= 64,
                                        false));
    }

    @Override
    public void clicked(int index, int button, ClickType type, Player player) {
        if (index >= 0 && index < PLAYER_SLOTS_START) {
            if (mirror || !getSlot(index).isActive()) {
                return;
            }
        }
        super.clicked(index, button, type, player);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        if (mirror && slot instanceof BufferSlot) {
            return false;
        }
        return slot.isActive();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (mirror) {
            return ItemStack.EMPTY;
        }
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < PLAYER_SLOTS_START
                ? moveItemStackTo(stack, PLAYER_SLOTS_START, slots.size(), true)
                : activePanel() == ITEM_PANEL
                        ? moveItemStackTo(stack, SIZE, PLAYER_SLOTS_START, false)
                        : moveItemStackTo(stack, 0, SIZE, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    private final class BufferSlot extends SlotItemHandler {
        private final boolean shared;

        private BufferSlot(ItemStackHandler inventory, int index, int x, int y, boolean shared) {
            super(inventory, index, x, y);
            this.shared = shared;
        }

        @Override
        public boolean isActive() {
            return !shared || activePanel() == ITEM_PANEL;
        }

        @Override
        public boolean isHighlightable() {
            return !mirror && isActive();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (mirror || !isActive() || isLockedPattern()) {
                return false;
            }
            if (shared || buffer != null) {
                return super.mayPlace(stack);
            }
            IPatternDetails details = PatternDetailsHelper.decodePattern(stack, owner.level());
            return details != null && details.supportsPushInputsToExternalInventory();
        }

        @Override
        public boolean mayPickup(Player player) {
            return !mirror && isActive() && !isLockedPattern() && super.mayPickup(player);
        }

        @Override
        public int getMaxStackSize() {
            return shared ? super.getMaxStackSize() : 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(getMaxStackSize(), stack.getMaxStackSize());
        }

        @Override
        public void setChanged() {
            if (!mirror && shared && buffer != null) {
                buffer.setChanged();
            }
        }

        private boolean isLockedPattern() {
            return !shared && isLocked(getSlotIndex());
        }
    }
}
