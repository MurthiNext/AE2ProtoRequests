package com.murthinext.ae2pr.item.cell.collapsed;

import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.core.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class CollapsedCellHandler implements ICellHandler {

    public static final ResourceLocation MODEL = Ids.of("block/drive/collapsed_item_storage_cell");

    @Override
    public boolean isCell(ItemStack is) {
        return is.getItem() == ModItems.COLLAPSED_ITEM_STORAGE_CELL.get();
    }

    @Nullable
    @Override
    public StorageCell getCellInventory(ItemStack is, @Nullable ISaveProvider host) {
        return isCell(is) ? new CellInventory(is, host) : null;
    }
}
