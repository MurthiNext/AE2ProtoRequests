package com.murthinext.ae2pr.machine.ore_processing_terminal;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.core.registry.ModGuide;

public final class OreProcessingTerminalClient {

    private OreProcessingTerminalClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                OreProcessingTerminal.definition(),
                Style.crystal(ModGuide.ORE_PROCESSING_TERMINAL_PAGE, 0xC89BFF),
                controller -> {});
    }
}
