package com.murthinext.ae2pr.machine.filter_press;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.core.registry.ModGuide;

public final class FilterPressClient {

    private FilterPressClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                FilterPress.definition(),
                Style.crystal(ModGuide.FILTER_PRESS_PAGE, 0x9CD3FF),
                controller -> MachineProcessingSounds.tick(controller, MachineProcessingSounds.Type.FILTER_PRESS));
    }
}
