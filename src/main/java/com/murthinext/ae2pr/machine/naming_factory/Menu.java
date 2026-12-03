package com.murthinext.ae2pr.machine.naming_factory;

import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.singleblock.AbstractSingleblockMachineMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import org.jetbrains.annotations.Nullable;

// 名称压印工厂容器菜单
final class Menu extends AbstractSingleblockMachineMenu<Controller> {

    static final MenuType<Menu> TYPE = IForgeMenuType.create(Menu::create);

    private static final int TEMPLATE_X = 120;
    private static final int TEMPLATE_Y = 50;
    private static final int INPUT_X = 80;
    private static final int INPUT_Y = 26;
    private static final int OUTPUT_X = 80;
    private static final int OUTPUT_Y = 74;

    Menu(MachineDefinition<Controller> definition, int id, Inventory playerInventory, @Nullable Controller machine) {
        super(definition, id, playerInventory, machine);
    }

    private static Menu create(int id, Inventory playerInventory, FriendlyByteBuf buffer) {
        MachineDefinition<Controller> definition = NamingFactory.registered();
        return new Menu(definition, id, playerInventory, readMachine(playerInventory.player, buffer, definition));
    }

    @Override
    protected void addMachineSlots(Controller machine) {
        addSlot(machineSlot(machine, Controller.SLOT_TEMPLATE, TEMPLATE_X, TEMPLATE_Y));
        addSlot(machineSlot(machine, Controller.SLOT_INPUT, INPUT_X, INPUT_Y));
        addSlot(outputSlot(machine, Controller.SLOT_OUTPUT, OUTPUT_X, OUTPUT_Y));
    }

    // 名称压印模板优先进模板槽，其余物品进输入槽
    @Override
    protected boolean moveToMachine(ItemStack stack) {
        if (AEItems.NAME_PRESS.isSameAs(stack)) {
            return moveItemStackTo(stack, Controller.SLOT_TEMPLATE, Controller.SLOT_TEMPLATE + 1, false);
        }
        return moveItemStackTo(stack, Controller.SLOT_INPUT, Controller.SLOT_INPUT + 1, false);
    }
}
