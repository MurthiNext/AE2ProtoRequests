package com.murthinext.ae2pr.api.tooltip;

import java.util.List;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public record ItemGridComponent(List<ItemStack> items, int maxColumns) implements TooltipComponent {

    public static final int DEFAULT_MAX_COLUMNS = 8;

    public ItemGridComponent {
        items = List.copyOf(items);
        maxColumns = Math.max(1, maxColumns);
    }

    public ItemGridComponent(List<ItemStack> items) {
        this(items, DEFAULT_MAX_COLUMNS);
    }
}
