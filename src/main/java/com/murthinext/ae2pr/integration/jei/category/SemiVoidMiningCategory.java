package com.murthinext.ae2pr.integration.jei.category;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.mining.MiningPoolSnapshot;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.core.registry.ModMachines;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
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

public final class SemiVoidMiningCategory implements IRecipeCategory<SemiVoidMiningCategory.Recipe> {

    public static final RecipeType<Recipe> RECIPE_TYPE =
            RecipeType.create(ae2pr.MODID, "semi_void_mining", Recipe.class);

    public static final int WIDTH = 176;
    public static final int HEIGHT = 114;

    private static final int COLS = 9;
    private static final int ROWS = 4;
    private static final int PAGE_CAPACITY = COLS * ROWS;
    private static final int GRID_X = 7;
    private static final int GRID_Y = 38;
    private static final int SLOT_STEP = 18;

    private static final int TITLE_COLOR = 0xFF2F3A44;
    private static final int SUBTITLE_COLOR = 0xFF556270;
    private static final int SEPARATOR_COLOR = 0xFFC2CCD4;

    private final IDrawable icon;
    private final IDrawable slotBackground;

    public SemiVoidMiningCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(
                ModMachines.geoProspector().item().getDefaultInstance());
        this.slotBackground = guiHelper.getSlotDrawable();
    }

    public record Recipe(
            String id,
            ResourceLocation dimension,
            @org.jetbrains.annotations.Nullable MiningStratum stratum,
            double breakChance,
            double oreChance,
            int pageIndex,
            int pageCount,
            List<MiningPoolSnapshot.DisplayEntry> entries) {}

    public static List<Recipe> buildRecipes(MiningPoolSnapshot snapshot) {
        List<Recipe> recipes = new ArrayList<>();
        for (MiningPoolSnapshot.Page page : snapshot.pages()) {
            List<MiningPoolSnapshot.DisplayEntry> all = page.entries();
            if (all.isEmpty()) {
                continue;
            }
            int pages = Math.max(1, (all.size() + PAGE_CAPACITY - 1) / PAGE_CAPACITY);
            String dimSlug =
                    page.dimension().getNamespace() + "_" + page.dimension().getPath();
            String stratumSlug = page.stratum() != null ? page.stratum().id() : "default";
            for (int p = 0; p < pages; p++) {
                int from = p * PAGE_CAPACITY;
                int to = Math.min(all.size(), from + PAGE_CAPACITY);
                recipes.add(new Recipe(
                        dimSlug + "_" + stratumSlug + "_" + p,
                        page.dimension(),
                        page.stratum(),
                        page.breakChance(),
                        page.oreChance(),
                        p + 1,
                        pages,
                        all.subList(from, to)));
            }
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
        List<MiningPoolSnapshot.DisplayEntry> entries = recipe.entries();
        for (int i = 0; i < entries.size() && i < PAGE_CAPACITY; i++) {
            MiningPoolSnapshot.DisplayEntry entry = entries.get(i);
            int col = i % COLS;
            int row = i / COLS;
            ItemStack display = resolveDisplayStack(entry);
            if (display.isEmpty()) {
                continue;
            }
            IRecipeSlotBuilder slot =
                    builder.addSlot(RecipeIngredientRole.OUTPUT, GRID_X + col * SLOT_STEP, GRID_Y + row * SLOT_STEP);
            slot.setBackground(slotBackground, -1, -1);
            slot.addItemStack(display);
            slot.addRichTooltipCallback((slotView, tooltip) -> addEntryTooltip(entry, tooltip));
        }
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
        if (recipe.pageCount() > 1) {
            header =
                    header.copy().append(Component.literal(" (" + recipe.pageIndex() + "/" + recipe.pageCount() + ")"));
        }
        graphics.drawString(font, header, 6, 6, TITLE_COLOR, false);

        Component rates = Component.translatable(
                "jei.ae2pr.semi_void_mining.rates",
                formatPercent(recipe.oreChance()),
                formatPercent(recipe.breakChance()));
        graphics.drawString(font, rates, 6, 18, SUBTITLE_COLOR, false);
        graphics.fill(6, 31, WIDTH - 6, 32, SEPARATOR_COLOR);
    }

    private static void addEntryTooltip(
            MiningPoolSnapshot.DisplayEntry entry, mezz.jei.api.gui.builder.ITooltipBuilder tooltip) {
        Block block = ForgeRegistries.BLOCKS.getValue(entry.blockId());
        if (block != null && block != Blocks.AIR) {
            tooltip.add(Component.translatable("jei.ae2pr.semi_void_mining.source_ore", block.getName())
                    .withStyle(ChatFormatting.GRAY));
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
        if (entry.previewDropItem() != null) {
            Item item = ForgeRegistries.ITEMS.getValue(entry.previewDropItem());
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        Block block = ForgeRegistries.BLOCKS.getValue(entry.blockId());
        if (block != null && block != Blocks.AIR) {
            Item blockItem = block.asItem();
            if (blockItem != Items.AIR) {
                return new ItemStack(blockItem);
            }
        }
        return ItemStack.EMPTY;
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
