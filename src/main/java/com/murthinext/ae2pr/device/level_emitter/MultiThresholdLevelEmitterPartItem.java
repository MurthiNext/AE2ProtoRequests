package com.murthinext.ae2pr.device.level_emitter;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.items.parts.PartItem;

public class MultiThresholdLevelEmitterPartItem extends PartItem<MultiThresholdLevelEmitterPart> {

    public MultiThresholdLevelEmitterPartItem(Properties properties) {
        super(properties, MultiThresholdLevelEmitterPart.class, MultiThresholdLevelEmitterPart::new);
    }

    public static void registerUpgrades(MultiThresholdLevelEmitterPartItem item) {
        Upgrades.add(AEItems.FUZZY_CARD, item, 1);
        Upgrades.add(AEItems.CRAFTING_CARD, item, 1);
    }
}
