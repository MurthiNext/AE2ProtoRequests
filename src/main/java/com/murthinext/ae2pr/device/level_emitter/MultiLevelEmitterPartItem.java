package com.murthinext.ae2pr.device.level_emitter;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.items.parts.PartItem;

public class MultiLevelEmitterPartItem extends PartItem<MultiLevelEmitterPart> {

    public MultiLevelEmitterPartItem(Properties properties) {
        super(properties, MultiLevelEmitterPart.class, MultiLevelEmitterPart::new);
    }

    public static void registerUpgrades(MultiLevelEmitterPartItem item) {
        Upgrades.add(AEItems.FUZZY_CARD, item, 1);
        Upgrades.add(AEItems.CRAFTING_CARD, item, 1);
    }
}
