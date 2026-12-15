package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.integration.jei.JeiRecipeInfo;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class CrystalAssemblyLineCategory extends AbstractMachineCategory<SimpleMultiblockRecipe> {

    public static final RecipeType<SimpleMultiblockRecipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "crystal_assembly_line", SimpleMultiblockRecipe.class);

    private static final int SLOT = SlotArea.SIZE;
    private static final int PADDING = 4;
    private static final int ITEM_COLS = 4;
    private static final int ITEM_ROWS = 4;
    private static final int FLUID_SLOT_COUNT = 4;
    private static final int ITEMS_X = PADDING;
    private static final int ITEMS_Y = PADDING;
    private static final int FLUID_X = PADDING + 89;
    private static final int OUTPUT_X = PADDING + 126;
    private static final int MODULE_Y = PADDING + SLOT + 2;
    private static final int MODULE_SLOT_COUNT = 5;
    private static final int PIPE_X = PADDING + 71;
    private static final int PIPE_Y = PADDING;
    private static final int PIPE_WIDTH = 54;
    private static final int PIPE_HEIGHT = 72;
    private static final int PIPE_TEXTURE_HEIGHT = 144;
    private static final long PIPE_CYCLE_MS = 2000L;
    private static final int INFO_Y = PADDING + ITEM_ROWS * SLOT + 8;
    private static final int WIDTH = OUTPUT_X + SLOT + PADDING;
    private static final int HEIGHT = INFO_Y + 3 * 10 + 2;
    private static final int COLOR_TEXT = 0x404040;
    private static final int COLOR_HINT = 0x808080;
    private static final ResourceLocation PIPE_TEXTURE = Ids.of("textures/gui/jei/crystal_assembly_line_pipes.png");

    public CrystalAssemblyLineCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModMachines.crystalAssemblyLine().block()), WIDTH, HEIGHT);
    }

    @Override
    public RecipeType<SimpleMultiblockRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.ae2pr.crystal_assembly_line");
    }

    @Override
    protected SlotArea itemInputs() {
        return new SlotArea(ITEM_COLS * ITEM_ROWS, ITEM_COLS, ITEMS_X, ITEMS_Y);
    }

    @Override
    protected SlotArea fluidInputs() {
        return SlotArea.column(FLUID_SLOT_COUNT, FLUID_X, ITEMS_Y);
    }

    @Override
    protected SlotArea itemOutputs() {
        return new SlotArea(1, 1, OUTPUT_X, ITEMS_Y);
    }

    @Override
    protected SlotArea moduleRequirements() {
        return new SlotArea(MODULE_SLOT_COUNT, 1, OUTPUT_X, MODULE_Y, false);
    }

    @Override
    protected int infoY() {
        return INFO_Y;
    }

    @Override
    protected void drawProcess(GuiGraphics graphics) {
        float progress = (Util.getMillis() % PIPE_CYCLE_MS) / (float) PIPE_CYCLE_MS;
        graphics.blit(
                PIPE_TEXTURE, PIPE_X, PIPE_Y, 0.0F, 0.0F, PIPE_WIDTH, PIPE_HEIGHT, PIPE_WIDTH, PIPE_TEXTURE_HEIGHT);
        int filled = Math.round(PIPE_WIDTH * progress);
        if (filled > 0) {
            graphics.blit(
                    PIPE_TEXTURE,
                    PIPE_X,
                    PIPE_Y,
                    0.0F,
                    PIPE_HEIGHT,
                    filled,
                    PIPE_HEIGHT,
                    PIPE_WIDTH,
                    PIPE_TEXTURE_HEIGHT);
        }
    }

    // 装配线只展示一个产物，超出部分单独提示
    @Override
    protected void drawInfo(GuiGraphics graphics, SimpleMultiblockRecipe recipe) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, JeiRecipeInfo.duration(recipe.getDuration()), PADDING, INFO_Y, COLOR_TEXT, false);
        graphics.drawString(
                font, JeiRecipeInfo.energy(recipe.getEnergyPerParallel()), PADDING, INFO_Y + 10, COLOR_TEXT, false);
        int hidden = recipe.getItemInputs().size() - ITEM_COLS * ITEM_ROWS;
        if (hidden > 0) {
            graphics.drawString(font, JeiRecipeInfo.moreInputs(hidden), PADDING, INFO_Y + 20, COLOR_HINT, false);
        } else if (recipe.getItemOutputs().size() > 1) {
            graphics.drawString(
                    font,
                    JeiRecipeInfo.moreOutputs(recipe.getItemOutputs().size() - 1),
                    PADDING,
                    INFO_Y + 20,
                    COLOR_HINT,
                    false);
        }
    }
}
