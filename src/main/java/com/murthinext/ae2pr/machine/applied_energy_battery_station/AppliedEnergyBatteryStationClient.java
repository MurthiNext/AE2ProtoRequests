package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.core.registry.ModGuide;

public final class AppliedEnergyBatteryStationClient {

    private AppliedEnergyBatteryStationClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                AppliedEnergyBatteryStation.registered(),
                Style.crystal(ModGuide.APPLIED_ENERGY_BATTERY_STATION_PAGE, 0x7FD4E8),
                controller -> {});
    }
}
