package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

public record RecipeSpec<R extends AbstractMultiblockRecipe>(
        @Nullable String id,
        int defaultDuration,
        RecipeConstraints constraints,
        List<ExtraRequirement> requirements,
        @Nullable Supplier<RecipeSerializer<R>> customSerializer) {

    public static RecipeSpec<SimpleMultiblockRecipe> simple(
            int duration, RecipeConstraints constraints, ExtraRequirement... requirements) {
        return new RecipeSpec<>(null, duration, constraints, List.of(requirements), null);
    }

    public static <R extends AbstractMultiblockRecipe> RecipeSpec<R> custom(
            String id, Supplier<RecipeSerializer<R>> serializer) {
        return new RecipeSpec<>(id, 0, RecipeConstraints.NONE, List.of(), serializer);
    }

    @SuppressWarnings("unchecked") // 简单配方恒为 SimpleMultiblockRecipe，与 R 一致
    public Binding<R> register(String defaultId) {
        String recipeId = id != null ? id : defaultId;
        RecipeRegistration<R> registration = customSerializer != null
                ? RecipeRegistration.custom(recipeId, customSerializer)
                : (RecipeRegistration<R>)
                        RecipeRegistration.simple(recipeId, defaultDuration, constraints, requirements);
        return new Binding<>(registration::type, registration::serializer);
    }

    public record Binding<R extends AbstractMultiblockRecipe>(
            Supplier<RecipeType<R>> typeSupplier, Supplier<RecipeSerializer<R>> serializerSupplier) {

        public RecipeType<R> type() {
            return typeSupplier.get();
        }

        public RecipeSerializer<R> serializer() {
            return serializerSupplier.get();
        }
    }
}
