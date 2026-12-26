package com.murthinext.ae2pr.item.cell.filter;

import appeng.api.config.FuzzyMode;
import appeng.api.config.IncludeExclude;
import appeng.api.stacks.AEKey;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.core.definitions.AEItems;
import appeng.items.AEBaseItem;
import appeng.items.contents.CellConfig;
import appeng.util.ConfigInventory;
import appeng.util.prioritylist.IPartitionList;
import com.murthinext.ae2pr.api.util.NbtUtils;
import net.minecraft.world.item.ItemStack;

public class FilterCellItem extends AEBaseItem implements ICellWorkbenchItem, FilterCell {

    public static final int CONFIG_SLOTS = 63;

    private static final int UPGRADE_SLOTS = 1;

    private static final String FUZZY_MODE_TAG = "FuzzyMode";

    public FilterCellItem(Properties properties) {
        super(properties);
    }

    @Override
    public IUpgradeInventory getUpgrades(ItemStack is) {
        return UpgradeInventories.forItem(is, UPGRADE_SLOTS);
    }

    @Override
    public ConfigInventory getConfigInventory(ItemStack is) {
        // filter 为 null：不限键类型
        return CellConfig.create(null, is, CONFIG_SLOTS);
    }

    @Override
    public FuzzyMode getFuzzyMode(ItemStack is) {
        return NbtUtils.getFuzzyMode(is, FUZZY_MODE_TAG);
    }

    @Override
    public void setFuzzyMode(ItemStack is, FuzzyMode fzMode) {
        NbtUtils.setFuzzyMode(is, FUZZY_MODE_TAG, fzMode);
    }

    public static IPartitionList createFilter(ItemStack cell) {
        var builder = IPartitionList.builder();
        if (cell.getItem() instanceof FilterCellItem item) {
            if (item.getUpgrades(cell).isInstalled(AEItems.FUZZY_CARD)) {
                builder.fuzzyMode(item.getFuzzyMode(cell));
            }
            builder.addAll(item.getConfigInventory(cell).keySet());
        }
        return builder.build();
    }

    public static boolean matches(ItemStack cell, AEKey key) {
        if (key == null) {
            return false;
        }
        return createFilter(cell).matchesFilter(key, IncludeExclude.WHITELIST);
    }
}
