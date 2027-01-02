package com.murthinext.ae2pr.api.tooltip;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ItemGridTooltip implements ClientTooltipComponent {

    private static final int CELL_SIZE = 18;
    private static final int GRID_PADDING = 1;
    private static final int BOTTOM_PADDING = 2;

    private static final int COLOR_OUTER = 0xFFC6C6C6;
    private static final int COLOR_SLOT_DARK = 0xFF373737;
    private static final int COLOR_SLOT_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_SLOT_FILL = 0xFF8B8B8B;

    private final List<ItemStack> items;
    private final int columns;
    private final int rows;
    private final int width;
    private final int height;

    public ItemGridTooltip(ItemGridComponent component) {
        this.items = component.items();
        int count = items.size();
        this.columns = count == 0 ? 0 : Math.min(count, component.maxColumns());
        this.rows = count == 0 ? 0 : (count + columns - 1) / columns;
        this.width = columns == 0 ? 0 : columns * CELL_SIZE + GRID_PADDING * 2;
        this.height = rows == 0 ? 0 : rows * CELL_SIZE + GRID_PADDING * 2 + BOTTOM_PADDING;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public int getWidth(Font font) {
        return width;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        if (items.isEmpty()) {
            return;
        }
        int boxHeight = rows * CELL_SIZE + GRID_PADDING * 2;
        graphics.fill(x, y, x + width, y + boxHeight, COLOR_OUTER);

        int startX = x + GRID_PADDING;
        int startY = y + GRID_PADDING;
        for (int i = 0; i < items.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int cellX = startX + col * CELL_SIZE;
            int cellY = startY + row * CELL_SIZE;
            drawSlot(graphics, cellX, cellY);
            graphics.renderItem(items.get(i), cellX + 1, cellY + 1);
        }
    }

    private static void drawSlot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + CELL_SIZE, y + CELL_SIZE, COLOR_SLOT_FILL);
        graphics.fill(x, y, x + CELL_SIZE - 1, y + 1, COLOR_SLOT_DARK);
        graphics.fill(x, y, x + 1, y + CELL_SIZE - 1, COLOR_SLOT_DARK);
        graphics.fill(x + 1, y + CELL_SIZE - 1, x + CELL_SIZE, y + CELL_SIZE, COLOR_SLOT_LIGHT);
        graphics.fill(x + CELL_SIZE - 1, y + 1, x + CELL_SIZE, y + CELL_SIZE, COLOR_SLOT_LIGHT);
    }
}
