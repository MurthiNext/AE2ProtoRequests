package com.murthinext.ae2pr.machine.matter_refining_pool;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.core.registry.ModGuide;

public final class MatterRefiningPoolClient {

    private MatterRefiningPoolClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                MatterRefiningPool.registered(),
                Style.crystal(ModGuide.MATTER_REFINING_POOL_PAGE, 0x7FD4E8),
                controller -> {});
    }
}
