package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

public record RecipeSpec(int defaultDuration, RecipeConstraints constraints, List<ExtraRequirement> requirements) {

    public RecipeSpec {
        Objects.requireNonNull(constraints, "constraints");
        requirements = List.copyOf(requirements);
    }

    public static RecipeSpec simple(int duration, RecipeConstraints constraints, ExtraRequirement... requirements) {
        return new RecipeSpec(duration, constraints, List.of(requirements));
    }

    public Binding register(String id) {
        RecipeRegistration registration = RecipeRegistration.simple(id, defaultDuration, constraints, requirements);
        return new Binding(registration::type, registration::serializer);
    }

    public record Binding(
            Supplier<RecipeType<SimpleMultiblockRecipe>> typeSupplier,
            Supplier<RecipeSerializer<SimpleMultiblockRecipe>> serializerSupplier) {

        public RecipeType<SimpleMultiblockRecipe> type() {
            return typeSupplier.get();
        }

        public RecipeSerializer<SimpleMultiblockRecipe> serializer() {
            return serializerSupplier.get();
        }
    }
}
