package com.murthinext.ae2pr.api.machine.multiblock;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.item.crafting.RecipeType;

final class ModeRecipes {

    private static final Map<MultiblockMode, Supplier<? extends RecipeType<?>>> BY_MODE = new IdentityHashMap<>();

    private ModeRecipes() {}

    static synchronized void bind(MultiblockMode mode, Supplier<? extends RecipeType<?>> recipeType) {
        if (BY_MODE.put(mode, recipeType) != null) {
            throw new IllegalStateException("Mode already has a recipe type: " + mode.id());
        }
    }

    static RecipeType<?> require(MultiblockMode mode) {
        Supplier<? extends RecipeType<?>> recipeType = BY_MODE.get(mode);
        if (recipeType == null) {
            throw new IllegalStateException("Mode has no recipe type: " + mode.id());
        }
        return recipeType.get();
    }
}
