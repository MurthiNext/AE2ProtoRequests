package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.integration.jei.multiblock.MultiblockPreviewRecipe;
import com.murthinext.ae2pr.integration.jei.multiblock.MultiblockPreviewWidget;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class MultiblockPreviewCategory implements IRecipeCategory<MultiblockPreviewRecipe> {

    public static final RecipeType<MultiblockPreviewRecipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "multiblock_preview", MultiblockPreviewRecipe.class);
    public static final int WIDTH = 160;
    public static final int HEIGHT = 220;

    private final IDrawable icon;

    public MultiblockPreviewCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(
                new ItemStack(ModMachines.crystalAssemblyLine().block()));
    }

    @Override
    public RecipeType<MultiblockPreviewRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.ae2pr.multiblock.title");
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public ResourceLocation getRegistryName(MultiblockPreviewRecipe recipe) {
        return recipe.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MultiblockPreviewRecipe recipe, IFocusGroup focuses) {
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStack(new ItemStack(recipe.controller()));
        MultiblockPreviewWidget.addMaterialSlots(builder);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, MultiblockPreviewRecipe recipe, IFocusGroup focuses) {
        List<IRecipeSlotDrawable> materialSlots =
                List.copyOf(builder.getRecipeSlots().getSlots());
        MultiblockPreviewWidget widget = new MultiblockPreviewWidget(recipe, materialSlots);
        builder.addSlottedWidget(widget, materialSlots);
        builder.addGuiEventListener(widget);
    }
}
