package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.integration.jei.render.AnimatedTextureDrawable;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class MatterEnergyConversionTowerCategory extends AbstractMachineCategory<SimpleMultiblockRecipe> {

    public static final RecipeType<SimpleMultiblockRecipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "matter_energy_conversion_tower", SimpleMultiblockRecipe.class);

    private static final int SLOT = SlotArea.SIZE;
    private static final int PROCESS_Y = 4;
    private static final int PROCESS_W = 58;
    private static final int PROCESS_H = 48;
    private static final int SLOT_Y = PROCESS_Y + (PROCESS_H - SLOT) / 2;
    private static final int INPUT_X = 16;
    private static final int PROCESS_X = INPUT_X + SLOT + 10;
    private static final int OUTPUT_X = PROCESS_X + PROCESS_W + 10;
    private static final int INFO_Y = PROCESS_Y + PROCESS_H + 6;
    private static final int WIDTH = 148;
    private static final int HEIGHT = INFO_Y + 22;

    private static final SlotArea ITEM_INPUTS = SlotArea.column(1, INPUT_X, SLOT_Y);
    private static final SlotArea FLUID_OUTPUTS = SlotArea.column(1, OUTPUT_X, SLOT_Y);

    private final IDrawable process;

    public MatterEnergyConversionTowerCategory(IGuiHelper guiHelper) {
        super(guiHelper, ModMachines.matterEnergyConversionTower().item().getDefaultInstance(), WIDTH, HEIGHT);
        process = new AnimatedTextureDrawable(
                Ids.of("textures/gui/jei/matter_energy_conversion_tower_process.png"), PROCESS_W, PROCESS_H, 40, 60);
    }

    @Override
    public RecipeType<SimpleMultiblockRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return ModMachines.matterEnergyConversionTower().block().getName();
    }

    @Override
    protected SlotArea itemInputs() {
        return ITEM_INPUTS;
    }

    @Override
    protected SlotArea fluidOutputs() {
        return FLUID_OUTPUTS;
    }

    @Override
    protected int infoY() {
        return INFO_Y;
    }

    @Override
    protected void drawProcess(GuiGraphics graphics) {
        process.draw(graphics, PROCESS_X, PROCESS_Y);
    }
}
