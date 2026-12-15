package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.murthinext.ae2pr.api.machine.MachineRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.RegistryObject;

final class RecipeRegistration<R extends AbstractMultiblockRecipe> {

    private final RegistryObject<RecipeType<R>> type;
    private final RegistryObject<RecipeSerializer<R>> serializer;

    private RecipeRegistration(String id, Factory<R> serializerFactory) {
        type = MachineRegistries.registerRecipeType(id);
        serializer = MachineRegistries.registerRecipeSerializer(id, () -> serializerFactory.create(this));
    }

    static RecipeRegistration<SimpleMultiblockRecipe> simple(
            String id, int defaultDuration, RecipeConstraints constraints, List<ExtraRequirement> requirements) {
        return new RecipeRegistration<>(
                id,
                registration -> new SimpleMultiblockRecipe.Serializer(
                        registration, defaultDuration, constraints, requirements));
    }

    static <R extends AbstractMultiblockRecipe> RecipeRegistration<R> custom(
            String id, Supplier<RecipeSerializer<R>> serializerFactory) {
        return new RecipeRegistration<>(id, registration -> serializerFactory.get());
    }

    RecipeType<R> type() {
        return type.get();
    }

    RecipeSerializer<R> serializer() {
        return serializer.get();
    }

    @FunctionalInterface
    interface Factory<R extends AbstractMultiblockRecipe> {
        RecipeSerializer<R> create(RecipeRegistration<R> registration);
    }
}
