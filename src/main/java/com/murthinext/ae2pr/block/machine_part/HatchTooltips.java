package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.machine.multiblock.port.HatchDescriptor;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchSharePolicy;
import java.util.List;
import net.minecraft.network.chat.Component;

final class HatchTooltips {

    private HatchTooltips() {}

    static void appendDescription(List<Component> tooltip, HatchDescriptor descriptor) {
        if (descriptor.descriptionKey() != null) {
            tooltip.add(Component.translatable(descriptor.descriptionKey()));
        }
    }

    static void appendShare(List<Component> tooltip, HatchSharePolicy policy) {
        tooltip.add(policy.text());
    }
}
