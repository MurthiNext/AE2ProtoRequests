package com.murthinext.ae2pr.api.machine.multiblock;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SimpleContainerData;
import org.jetbrains.annotations.Nullable;

final class DefaultMenu<E extends AbstractMultiblockControllerBlockEntity> extends AbstractMultiblockControllerMenu<E> {

    private static final int SWITCH_MODE = 0;
    private static final int DATA_MODE = DATA_COUNT;

    private final List<MultiblockMode> modes;

    DefaultMenu(MultiblockMachineDefinition<E> definition, int id, Inventory inventory, @Nullable E controller) {
        super(definition, id, inventory, controller, definition.modes().isEmpty() ? 0 : 1);
        this.modes = definition.modes();
    }

    DefaultMenu(MultiblockMachineDefinition<E> definition, int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(definition, id, inventory, readController(inventory.player, buffer, definition));
    }

    @Override
    public boolean hasModeSwitch() {
        return !modes.isEmpty();
    }

    @Override
    public int modeSwitchButtonId() {
        return modes.isEmpty() ? -1 : SWITCH_MODE;
    }

    @Nullable
    @Override
    public MultiblockMode getMode() {
        if (modes.isEmpty()) {
            return null;
        }
        int ordinal = data().get(DATA_MODE);
        return ordinal >= 0 && ordinal < modes.size() ? modes.get(ordinal) : modes.get(0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != SWITCH_MODE) {
            return super.clickMenuButton(player, id);
        }
        if (!(controller instanceof AbstractModeMultiblockControllerBlockEntity<?> machine)
                || !stillValid(player)
                || !machine.switchMode()) {
            return false;
        }
        broadcastChanges();
        return true;
    }

    @Override
    protected void writeExtraData(SimpleContainerData data) {
        if (!modes.isEmpty() && controller instanceof AbstractModeMultiblockControllerBlockEntity<?> machine) {
            data.set(DATA_MODE, machine.getMode().ordinal());
        }
    }
}
