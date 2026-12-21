package com.murthinext.ae2pr.integration.jei.category;

import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.block.cauldron.RebirthCauldronBlockEntity;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

public final class SpecialWorldInteractionCategory implements IRecipeCategory<SpecialWorldInteractionCategory.Guide> {

    public static final RecipeType<Guide> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "special_world_interaction", Guide.class);

    private static final String LANG = "jei.ae2pr.special_world_interaction.";
    public static final int WIDTH = 260;
    public static final int HEIGHT = 150;

    private final IDrawable icon;

    public SpecialWorldInteractionCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(
                ModMaterials.REBIRTH_CATALYST.fluid().orElseThrow().bucket().get().getDefaultInstance());
    }

    public record Guide(
            String id,
            Component title,
            Component description,
            List<ItemStack> inputs,
            List<ItemStack> outputs,
            BlockState block,
            ItemStack item) {}

    public static List<Guide> guides() {
        ItemStack crystal = AEItems.CERTUS_QUARTZ_CRYSTAL.stack();
        ItemStack bucket = ModMaterials.REBIRTH_CATALYST.fluid().orElseThrow().bucket().get().getDefaultInstance();
        return List.of(new Guide(
                "rebirth_cauldron",
                Component.translatable(LANG + "rebirth_cauldron.title"),
                Component.translatable(
                        LANG + "rebirth_cauldron.description",
                        RebirthCauldronBlockEntity.CYCLE_TICKS / 20,
                        RebirthCauldronBlockEntity.MAX_OUTPUT_PER_CYCLE,
                        RebirthCauldronBlockEntity.DUPLICATION_LIMIT),
                List.of(new ItemStack(Items.CAULDRON), bucket, crystal.copy()),
                List.of(crystal.copy()),
                ModBlocks.REBIRTH_CAULDRON.get().defaultBlockState(),
                crystal));
    }

    @Override
    public RecipeType<Guide> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(LANG + "title");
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
    public ResourceLocation getRegistryName(Guide guide) {
        return Ids.of("special_world_interaction/" + guide.id());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Guide guide, IFocusGroup focuses) {
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(guide.inputs());
        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStacks(guide.outputs());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Guide guide, IFocusGroup focuses) {
        builder.addWidget(new SpecialWorldInteractionWidget(guide));
    }
}
