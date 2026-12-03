package com.murthinext.ae2pr.machine.crystal_assembly_line;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.core.registry.ModGuide;

public final class CrystalAssemblyLineClient {

    private CrystalAssemblyLineClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                CrystalAssemblyLine.definition(),
                Style.crystal(ModGuide.CRYSTAL_ASSEMBLY_LINE_PAGE, 0x55FFFF),
                controller ->
                        MachineProcessingSounds.tick(controller, MachineProcessingSounds.Type.CRYSTAL_ASSEMBLY_LINE));
    }
}
