package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.mining.MiningPoolSnapshot;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.tooltip.ItemGridComponent;
import com.murthinext.ae2pr.core.registry.ModMachines;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.placement.VerticalAlignment;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IScrollGridWidget;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class SemiVoidMiningCategory implements IRecipeCategory<SemiVoidMiningCategory.Recipe> {

    public static final RecipeType<Recipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "semi_void_mining", Recipe.class);

    public static final int WIDTH = 176;

    private static final int COLS = 8;
    private static final int ROWS = 5;
    private static final int SLOT_SIZE = 18;
    private static final int GRID_Y = 36;
    private static final int BOTTOM_MARGIN = 4;
    public static final int HEIGHT = GRID_Y + ROWS * SLOT_SIZE + BOTTOM_MARGIN;

    private static final int TITLE_COLOR = 0xFF2F3A44;
    private static final int SUBTITLE_COLOR = 0xFF556270;
    private static final int SEPARATOR_COLOR = 0xFF3C5F80;

    private final IDrawable icon;

    public SemiVoidMiningCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(
                ModMachines.geoProspector().item().getDefaultInstance());
    }

    public record Recipe(
            String id,
            ResourceLocation dimension,
            @Nullable MiningStratum stratum,
            double breakChance,
            double oreChance,
            List<MiningPoolSnapshot.DisplayEntry> entries) {}

    public static List<Recipe> buildRecipes(MiningPoolSnapshot snapshot) {
        List<Recipe> recipes = new ArrayList<>();
        for (MiningPoolSnapshot.Page page : snapshot.pages()) {
            List<MiningPoolSnapshot.DisplayEntry> all = page.entries();
            if (all.isEmpty()) {
                continue;
            }
            String dimSlug =
                    page.dimension().getNamespace() + "_" + page.dimension().getPath();
            String stratumSlug = page.stratum() != null ? page.stratum().id() : "default";
            recipes.add(new Recipe(
                    dimSlug + "_" + stratumSlug,
                    page.dimension(),
                    page.stratum(),
                    page.breakChance(),
                    page.oreChance(),
                    all));
        }
        return recipes;
    }

    @Override
    public RecipeType<Recipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.ae2pr.semi_void_mining.title");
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
    public ResourceLocation getRegistryName(Recipe recipe) {
        return Ids.of("semi_void_mining/" + recipe.id());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST)
                .addItemStack(ModMachines.geoProspector().item().getDefaultInstance());
        for (MiningPoolSnapshot.DisplayEntry entry : recipe.entries()) {
            ItemStack display = resolveDisplayStack(entry);
            if (display.isEmpty()) {
                continue;
            }
            IRecipeSlotBuilder slot = builder.addOutputSlot();
            slot.addItemStack(display);
            slot.addRichTooltipCallback((slotView, tooltip) -> addEntryTooltip(entry, tooltip));
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        List<IRecipeSlotDrawable> outputSlots = builder.getRecipeSlots().getSlots(RecipeIngredientRole.OUTPUT);
        IScrollGridWidget scrollGrid = builder.addScrollGridWidget(outputSlots, COLS, ROWS);
        scrollGrid.setPosition(
                0, GRID_Y, WIDTH, HEIGHT - GRID_Y - BOTTOM_MARGIN, HorizontalAlignment.CENTER, VerticalAlignment.TOP);
    }

    @Override
    public void draw(
            Recipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        Component stratumName = recipe.stratum() != null
                ? Component.translatable(recipe.stratum().translationKey())
                : Component.translatable("jei.ae2pr.semi_void_mining.stratum.default");
        Component header = Component.translatable(
                "jei.ae2pr.semi_void_mining.header", formatDimension(recipe.dimension()), stratumName);
        graphics.drawString(font, header, 6, 6, TITLE_COLOR, false);

        Component rates = Component.translatable(
                "jei.ae2pr.semi_void_mining.rates",
                formatPercent(recipe.oreChance()),
                formatPercent(recipe.breakChance()));
        graphics.drawString(font, rates, 6, 18, SUBTITLE_COLOR, false);
        graphics.fill(6, 30, WIDTH - 6, 31, SEPARATOR_COLOR);
    }

    private static void addEntryTooltip(MiningPoolSnapshot.DisplayEntry entry, ITooltipBuilder tooltip) {
        List<ItemStack> sourceStacks = resolveSourceStacks(entry);
        if (!sourceStacks.isEmpty()) {
            tooltip.add(Component.translatable("jei.ae2pr.semi_void_mining.source_ores")
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(new ItemGridComponent(sourceStacks));
        }
        tooltip.add(Component.translatable("jei.ae2pr.semi_void_mining.share", formatPercent(entry.relativeChance()))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(
                Component.translatable("jei.ae2pr.semi_void_mining.y_range", entry.minY(), entry.maxY(), entry.peakY())
                        .withStyle(ChatFormatting.GRAY));
        if (entry.biomeBoosted()) {
            tooltip.add(Component.translatable("jei.ae2pr.semi_void_mining.biome_boost")
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    private static ItemStack resolveDisplayStack(MiningPoolSnapshot.DisplayEntry entry) {
        Item item = ForgeRegistries.ITEMS.getValue(entry.outputItem());
        if (item != null && item != Items.AIR) {
            return new ItemStack(item);
        }
        for (ResourceLocation blockId : entry.sourceBlocks()) {
            Block block = ForgeRegistries.BLOCKS.getValue(blockId);
            if (block != null && block != Blocks.AIR) {
                Item blockItem = block.asItem();
                if (blockItem != Items.AIR) {
                    return new ItemStack(blockItem);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static List<ItemStack> resolveSourceStacks(MiningPoolSnapshot.DisplayEntry entry) {
        List<ItemStack> result = new ArrayList<>(entry.sourceBlocks().size());
        Set<Item> seen = new LinkedHashSet<>();
        for (ResourceLocation blockId : entry.sourceBlocks()) {
            Block block = ForgeRegistries.BLOCKS.getValue(blockId);
            if (block == null || block == Blocks.AIR) {
                continue;
            }
            Item item = block.asItem();
            if (item != Items.AIR && seen.add(item)) {
                result.add(new ItemStack(item));
            }
        }
        return result;
    }

    private static String formatDimension(ResourceLocation dimension) {
        if ("minecraft".equals(dimension.getNamespace())) {
            return switch (dimension.getPath()) {
                case "overworld" ->
                    Component.translatable("jei.ae2pr.semi_void_mining.dim.overworld")
                            .getString();
                case "the_nether" ->
                    Component.translatable("jei.ae2pr.semi_void_mining.dim.nether")
                            .getString();
                case "the_end" ->
                    Component.translatable("jei.ae2pr.semi_void_mining.dim.end").getString();
                default -> dimension.toString();
            };
        }
        return dimension.toString();
    }

    private static String formatPercent(double ratio) {
        double pct = ratio * 100.0D;
        if (pct >= 10.0D) {
            return String.format(Locale.ROOT, "%.1f%%", pct);
        }
        return String.format(Locale.ROOT, "%.2f%%", pct);
    }
}
