package com.murthinext.ae2pr.device.computation_controller;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import com.murthinext.ae2pr.api.computation.ComputationSnapshot;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;

public class ComputationControllerMenu extends AEBaseMenu {

    public static final MenuType<ComputationControllerMenu> TYPE = MenuTypeBuilder.create(
                    ComputationControllerMenu::new, ComputationControllerBlockEntity.class)
            .withMenuTitle(host -> Component.translatable("block.ae2pr.computation_controller"))
            .build("computation_controller");

    private final ComputationControllerBlockEntity host;

    @GuiSync(0)
    public int totalDataEndpoints;

    @GuiSync(1)
    public int usedDataEndpoints;

    @GuiSync(2)
    public int activeSenders;

    @GuiSync(3)
    public int activeReceivers;

    public ComputationControllerMenu(
            MenuType<ComputationControllerMenu> menuType,
            int id,
            Inventory playerInventory,
            ComputationControllerBlockEntity host) {
        super(menuType, id, playerInventory, host);
        this.host = host;
        PlayerInventoryLayout.STANDARD.forEachSlot((index, x, y) -> addSlot(new Slot(playerInventory, index, x, y)));
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            ComputationSnapshot snapshot = host.getComputationSnapshot();
            totalDataEndpoints = snapshot.totalDataEndpoints();
            usedDataEndpoints = snapshot.usedDataEndpoints();
            activeSenders = snapshot.activeSenders();
            activeReceivers = snapshot.activeReceivers();
        }
        super.broadcastChanges();
    }
}
