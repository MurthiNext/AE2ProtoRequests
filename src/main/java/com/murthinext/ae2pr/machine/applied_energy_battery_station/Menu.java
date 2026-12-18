package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerMenu;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import org.jetbrains.annotations.Nullable;

final class Menu extends AbstractMultiblockControllerMenu<Controller> {

    static final MenuType<Menu> TYPE = IForgeMenuType.create(Menu::new);

    private static final int EXTRA_HEIGHT = 32;
    private static final PlayerInventoryLayout LAYOUT = new PlayerInventoryLayout(
            PlayerInventoryLayout.STANDARD.x(),
            PlayerInventoryLayout.STANDARD.y() + EXTRA_HEIGHT,
            PlayerInventoryLayout.STANDARD.hotbarY() + EXTRA_HEIGHT);

    private static final int SYNC_INTERVAL_TICKS = 10;

    private double storedPower;
    private double maxPower;
    private int cellCount;
    private int layers;
    private double[] inputPeaks = new double[Controller.HISTORY_SECONDS];
    private double[] outputPeaks = new double[Controller.HISTORY_SECONDS];
    private int syncTicks = SYNC_INTERVAL_TICKS;

    Menu(
            MultiblockMachineDefinition<Controller> definition,
            int id,
            Inventory playerInventory,
            @Nullable Controller controller) {
        super(definition, id, playerInventory, controller, 0);
    }

    private Menu(int id, Inventory playerInventory, FriendlyByteBuf buffer) {
        this(
                AppliedEnergyBatteryStation.registered(),
                id,
                playerInventory,
                readController(playerInventory.player, buffer, AppliedEnergyBatteryStation.registered()));
    }

    @Override
    protected int upgradeSlotCount() {
        return 0;
    }

    @Override
    public PlayerInventoryLayout inventoryLayout() {
        return LAYOUT;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!clientSide && controller != null && owner() instanceof ServerPlayer player) {
            if (++syncTicks >= SYNC_INTERVAL_TICKS) {
                syncTicks = 0;
                ModNetwork.sendToPlayer(
                        player,
                        new SyncPacket(
                                containerId,
                                controller.getStationStoredPower(),
                                controller.getStationMaxPower(),
                                controller.getCellCount(),
                                controller.getLayers(),
                                controller.orderedInputPeaks(),
                                controller.orderedOutputPeaks()));
            }
        }
    }

    void applySync(SyncPacket packet) {
        storedPower = packet.storedPower();
        maxPower = packet.maxPower();
        cellCount = packet.cellCount();
        layers = packet.layers();
        inputPeaks = packet.inputPeaks();
        outputPeaks = packet.outputPeaks();
    }

    double getStoredPower() {
        return storedPower;
    }

    double getMaxPower() {
        return maxPower;
    }

    int getCellCount() {
        return cellCount;
    }

    int getLayers() {
        return layers;
    }

    double[] getInputPeaks() {
        return inputPeaks;
    }

    double[] getOutputPeaks() {
        return outputPeaks;
    }
}
