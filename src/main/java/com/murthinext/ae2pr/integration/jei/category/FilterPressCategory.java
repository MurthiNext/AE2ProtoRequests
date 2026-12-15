package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import com.murthinext.ae2pr.core.registry.ModMachines;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.world.item.ItemStack;

public class FilterPressCategory extends AbstractSimpleMachineCategory {

    public static final RecipeType<SimpleMultiblockRecipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "filter_press", SimpleMultiblockRecipe.class);

    public FilterPressCategory(IGuiHelper guiHelper) {
        super(
                guiHelper,
                RECIPE_TYPE,
                new ItemStack(ModMachines.filterPress().block()),
                "block.ae2pr.filter_press",
                "textures/gui/jei/filter_press_process.png");
    }

    @Override
    protected SlotArea fluidInputs() {
        return SlotArea.column(1, 4, 26);
    }

    @Override
    protected SlotArea itemOutputs() {
        return new SlotArea(4, 2, 100, 4);
    }

    @Override
    protected SlotArea fluidOutputs() {
        return SlotArea.column(2, 136, 4);
    }
}
