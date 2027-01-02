package com.murthinext.ae2pr.machine.geo_prospector;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.singleblock.AbstractSingleblockMachineMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import org.jetbrains.annotations.Nullable;

final class Menu extends AbstractSingleblockMachineMenu<Controller> {

    static final MenuType<Menu> TYPE = IForgeMenuType.create(Menu::create);

    static final int OUTPUT_X = 97;
    static final int OUTPUT_Y = 44;
    static final int OUTPUT_COLS = 3;
    static final int OUTPUT_ROWS = 3;
    static final int OUTPUT_STEP = 18;
    static final int BUTTON_RESCAN = CUSTOM_BUTTON_START;

    Menu(MachineDefinition<Controller> definition, int id, Inventory playerInventory, @Nullable Controller machine) {
        super(definition, id, playerInventory, machine);
    }

    private static Menu create(int id, Inventory playerInventory, FriendlyByteBuf buffer) {
        MachineDefinition<Controller> definition = GeoProspector.registered();
        return new Menu(definition, id, playerInventory, readMachine(playerInventory.player, buffer, definition));
    }

    @Override
    protected void addMachineSlots(Controller machine) {
        for (int row = 0; row < OUTPUT_ROWS; row++) {
            for (int col = 0; col < OUTPUT_COLS; col++) {
                int slot = row * OUTPUT_COLS + col;
                addSlot(outputSlot(machine, slot, OUTPUT_X + col * OUTPUT_STEP, OUTPUT_Y + row * OUTPUT_STEP));
            }
        }
    }

    @Override
    protected boolean moveToMachine(ItemStack stack) {
        return false;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_RESCAN && machine != null && stillValid(player)) {
            machine.rescanFromTop();
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}
