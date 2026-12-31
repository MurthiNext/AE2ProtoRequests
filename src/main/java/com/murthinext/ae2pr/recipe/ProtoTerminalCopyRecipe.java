package com.murthinext.ae2pr.recipe;

import com.murthinext.ae2pr.api.util.StackUtils;
import com.murthinext.ae2pr.core.registry.ModItems;
import com.murthinext.ae2pr.core.registry.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.IShapedRecipe;

public final class ProtoTerminalCopyRecipe extends CustomRecipe implements IShapedRecipe<CraftingContainer> {

    private static final int GRID_SIZE = 3;
    private static final int SLOT_COUNT = GRID_SIZE * GRID_SIZE;
    private static final int CENTER_SLOT = SLOT_COUNT / 2;
    private static final TagKey<Item> METEOR_STEEL_PLATE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("forge", "plates/meteor_steel"));

    public ProtoTerminalCopyRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return !terminal(container).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        return StackUtils.singleCopy(terminal(container));
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return new ItemStack(ModItems.PROTO_TERMINAL.get());
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        var ingredients = NonNullList.withSize(SLOT_COUNT, Ingredient.EMPTY);
        for (int slot = 0; slot < ingredients.size(); slot++) {
            ingredients.set(
                    slot,
                    slot == CENTER_SLOT
                            ? Ingredient.of(ModItems.PROTO_TERMINAL.get())
                            : Ingredient.of(METEOR_STEEL_PLATE));
        }
        return ingredients;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {
        var remaining = NonNullList.withSize(container.getContainerSize(), ItemStack.EMPTY);
        var terminal = terminal(container);
        if (!terminal.isEmpty()) {
            remaining.set(CENTER_SLOT, StackUtils.singleCopy(terminal));
        }
        return remaining;
    }

    private static ItemStack terminal(CraftingContainer container) {
        if (container.getWidth() != GRID_SIZE
                || container.getHeight() != GRID_SIZE
                || container.getContainerSize() != SLOT_COUNT) {
            return ItemStack.EMPTY;
        }
        var terminal = container.getItem(CENTER_SLOT);
        if (!terminal.is(ModItems.PROTO_TERMINAL.get())) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (slot != CENTER_SLOT && !container.getItem(slot).is(METEOR_STEEL_PLATE)) {
                return ItemStack.EMPTY;
            }
        }
        return terminal;
    }

    @Override
    public boolean isSpecial() {
        return false;
    }

    @Override
    public int getRecipeWidth() {
        return GRID_SIZE;
    }

    @Override
    public int getRecipeHeight() {
        return GRID_SIZE;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= GRID_SIZE && height >= GRID_SIZE;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.PROTO_TERMINAL_COPY.get();
    }
}
