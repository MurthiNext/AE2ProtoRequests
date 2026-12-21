package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

public final class AppliedEnergyBatteryStation {

    static final int MIN_REPEAT_SLICES = 1;
    static final int MAX_REPEAT_SLICES = 18;

    private static MultiblockMachineDefinition<Controller> definition;

    private AppliedEnergyBatteryStation() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("applied_energy_battery_station", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_LIGHT_BLUE))
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> 1)
                .speedUpgrades(0)
                .menu(() -> Menu.TYPE, Menu::new)
                .register();
        return definition;
    }

    public static void registerPacket(SimpleChannel channel, int id) {
        channel.registerMessage(
                id,
                SyncPacket.class,
                SyncPacket::encode,
                SyncPacket::decode,
                SyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Applied-energy battery station not registered");
    }
}
