package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.murthinext.ae2pr.api.machine.MachineRegistryHook;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.RegistryObject;

final class RecipeRegistration {

    private final RegistryObject<RecipeType<SimpleMultiblockRecipe>> type;
    private final RegistryObject<RecipeSerializer<SimpleMultiblockRecipe>> serializer;

    private RecipeRegistration(
            String id, int defaultDuration, RecipeConstraints constraints, List<ExtraRequirement> requirements) {
        type = MachineRegistryHook.registerRecipeType(id);
        serializer = MachineRegistryHook.registerRecipeSerializer(
                id, () -> new SimpleMultiblockRecipe.Serializer(this, defaultDuration, constraints, requirements));
    }

    static RecipeRegistration simple(
            String id, int defaultDuration, RecipeConstraints constraints, List<ExtraRequirement> requirements) {
        return new RecipeRegistration(id, defaultDuration, constraints, requirements);
    }

    RecipeType<SimpleMultiblockRecipe> type() {
        return type.get();
    }

    RecipeSerializer<SimpleMultiblockRecipe> serializer() {
        return serializer.get();
    }
}
