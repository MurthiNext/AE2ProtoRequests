package com.murthinext.ae2pr.integration.jei.category;

import appeng.core.definitions.AEBlocks;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.block.sculk.BuddingSculkCrystalBlock;
import com.murthinext.ae2pr.block.sculk.SculkCrystalClusterBlock;
import com.murthinext.ae2pr.block.sculk.SculkInfection;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModItems;
import java.util.List;
import java.util.Objects;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class SculkCultivationCategory implements IRecipeCategory<SculkCultivationCategory.Guide> {

    public static final RecipeType<Guide> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "sculk_cultivation", Guide.class);

    private static final String LANG = "jei.ae2pr.sculk_cultivation.";
    private static final String GROWTH = "growth";
    private static final int WIDTH = 160;
    private static final int HEIGHT = 138;
    private static final int PADDING = 6;
    private static final int ITEM_SIZE = 16;
    private static final int SLOT_Y = 27;
    private static final int SLOT_OFFSET = 40;
    private static final int INPUT_X = WIDTH / 2 - SLOT_OFFSET - ITEM_SIZE / 2;
    private static final int OUTPUT_X = WIDTH / 2 + SLOT_OFFSET - ITEM_SIZE / 2;
    private static final int COLOR_TEXT = 0x404040;

    private final IDrawable icon;
    private final IDrawable arrow;

    public SculkCultivationCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.FLAWLESS_BUDDING_SCULK_CRYSTAL.get()));
        arrow = guiHelper.createDrawable(Ids.of("textures/gui/jei/recipe_arrow.png"), 0, 0, 22, 16);
    }

    public record Guide(
            String id,
            List<ItemStack> catalysts,
            List<ItemStack> inputs,
            List<ItemStack> outputs,
            Component description) {}

    public static List<Guide> guides() {
        Block flawless = ModBlocks.FLAWLESS_BUDDING_SCULK_CRYSTAL.get();
        Block flawed = ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get();
        Block chipped = ModBlocks.CHIPPED_BUDDING_SCULK_CRYSTAL.get();
        Block damaged = ModBlocks.DAMAGED_BUDDING_SCULK_CRYSTAL.get();
        int clusterDropCount = SculkCrystalClusterBlock.CLUSTER_DROP_COUNT;
        return List.of(
                spreadGuide(
                        "infection",
                        List.of(
                                AEBlocks.FLAWLESS_BUDDING_QUARTZ.block(),
                                AEBlocks.FLAWED_BUDDING_QUARTZ.block(),
                                AEBlocks.CHIPPED_BUDDING_QUARTZ.block(),
                                AEBlocks.DAMAGED_BUDDING_QUARTZ.block())),
                spreadGuide("repair", List.of(damaged, chipped)),
                new Guide(
                        "shriek",
                        List.of(new ItemStack(Blocks.SCULK_SHRIEKER)),
                        List.of(new ItemStack(flawed)),
                        List.of(new ItemStack(flawless)),
                        Component.translatable(LANG + "shriek.description", SculkInfection.SHRIEKER_UPGRADE_CHANCE)),
                new Guide(
                        GROWTH,
                        List.of(
                                new ItemStack(flawless),
                                new ItemStack(flawed),
                                new ItemStack(chipped),
                                new ItemStack(damaged)),
                        List.of(new ItemStack(ModBlocks.SCULK_CRYSTAL_CLUSTER.get())),
                        List.of(new ItemStack(ModItems.SCULK_CRYSTAL.get(), clusterDropCount)),
                        Component.translatable(
                                LANG + "growth.description", BuddingSculkCrystalBlock.DECAY_CHANCE, clusterDropCount)));
    }

    private static Guide spreadGuide(String id, List<Block> inputs) {
        List<ItemStack> outputs = inputs.stream()
                .map(Block::defaultBlockState)
                .map(SculkInfection::conversionResult)
                .map(Objects::requireNonNull)
                .map(BlockState::getBlock)
                .map(ItemStack::new)
                .toList();
        return new Guide(
                id,
                List.of(new ItemStack(Blocks.SCULK_CATALYST)),
                inputs.stream().map(ItemStack::new).toList(),
                outputs,
                Component.translatable(LANG + id + ".description"));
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
    public IDrawable getIcon() {
        return icon;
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
    public ResourceLocation getRegistryName(Guide guide) {
        return Ids.of("sculk_cultivation/" + guide.id());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Guide guide, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CATALYST, WIDTH - PADDING - ITEM_SIZE, PADDING)
                .setStandardSlotBackground()
                .addItemStacks(guide.catalysts());
        if (GROWTH.equals(guide.id())) {
            builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStacks(guide.inputs());
        }

        IRecipeSlotBuilder input = builder.addInputSlot(INPUT_X, SLOT_Y)
                .setStandardSlotBackground()
                .addItemStacks(guide.inputs());
        IRecipeSlotBuilder output = builder.addOutputSlot(OUTPUT_X, SLOT_Y)
                .setStandardSlotBackground()
                .addItemStacks(guide.outputs());
        builder.createFocusLink(input, output);
    }

    @Override
    public void draw(Guide guide, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, Component.translatable(LANG + guide.id()), PADDING, 10, COLOR_TEXT, false);
        arrow.draw(graphics, (WIDTH - arrow.getWidth()) / 2, SLOT_Y);
        graphics.drawWordWrap(font, guide.description(), PADDING, 51, WIDTH - 2 * PADDING, COLOR_TEXT);
    }
}
