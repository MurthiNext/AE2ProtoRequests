package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.integration.jei.JeiRecipeInfo;
import com.murthinext.ae2pr.machine.high_reactivity_lava_smelter.HighReactivityLavaSmelter;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class HighReactivityLavaSmelterCategory extends AbstractMachineCategory<SimpleMultiblockRecipe> {

    public static final RecipeType<SimpleMultiblockRecipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "high_reactivity_lava_smelter", SimpleMultiblockRecipe.class);

    private static final int WIDTH = 142;
    private static final int HEIGHT = 98;
    private static final int OUTPUT_X = 117;
    private static final int OUTPUT_Y = 12;
    private static final int MAX_RESULTS = 2;
    private static final int INFO_Y = 67;
    private static final int COLOR_TEXT = 0x404040;

    private static final int ITEM_COLS = 2;
    private static final int ITEM_ROWS = 2;
    private static final int ITEM_COUNT = ITEM_COLS * ITEM_ROWS;
    private static final int FLUID_COUNT = 2;
    private static final int SLOT_X = 21;
    private static final int SLOT_Y = 13;
    private static final int FLUID_COL = 2;
    private static final int SLOT_STEP = 18;
    private static final int FLUID_X = SLOT_X + FLUID_COL * SLOT_STEP;
    private static final ResourceLocation FURNACE_TEXTURE =
            Ids.of("textures/gui/jei/high_reactivity_lava_smelter_furnace.png");
    private static final int FURNACE_X = 7;
    private static final int FURNACE_Y = 4;
    private static final int FURNACE_WIDTH = 104;
    private static final int FURNACE_HEIGHT = 54;

    public HighReactivityLavaSmelterCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModMachines.highReactivityLavaSmelter().block()), WIDTH, HEIGHT);
    }

    @Override
    public RecipeType<SimpleMultiblockRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.ae2pr.high_reactivity_lava_smelter");
    }

    // 炉膛贴图自带槽位底纹
    @Override
    protected SlotArea itemInputs() {
        return new SlotArea(ITEM_COUNT, ITEM_COLS, SLOT_X, SLOT_Y, false);
    }

    @Override
    protected SlotArea fluidInputs() {
        return new SlotArea(FLUID_COUNT, 1, FLUID_X, SLOT_Y, false);
    }

    @Override
    protected SlotArea itemOutputs() {
        return new SlotArea(MAX_RESULTS, 1, OUTPUT_X, OUTPUT_Y);
    }

    @Override
    protected int infoY() {
        return INFO_Y;
    }

    @Override
    protected boolean showsHiddenHint() {
        return false;
    }

    @Override
    protected void drawProcess(GuiGraphics graphics) {
        graphics.blit(
                FURNACE_TEXTURE,
                FURNACE_X,
                FURNACE_Y,
                0.0F,
                0.0F,
                FURNACE_WIDTH,
                FURNACE_HEIGHT,
                FURNACE_WIDTH,
                FURNACE_HEIGHT);
    }

    @Override
    protected void drawInfo(GuiGraphics graphics, SimpleMultiblockRecipe recipe) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(
                font,
                Component.translatable(
                        "jei.ae2pr.high_reactivity_lava_smelter.durability_cost",
                        AmountText.exact(recipe.getExtraRequirement(HighReactivityLavaSmelter.DURABILITY_COST))),
                4,
                INFO_Y,
                COLOR_TEXT,
                false);
        graphics.drawString(font, JeiRecipeInfo.duration(recipe.getDuration()), 4, INFO_Y + 10, COLOR_TEXT, false);
    }
}
