package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

public final class SimpleMultiblockRecipe extends AbstractMultiblockRecipe {

    private final RecipeRegistration<SimpleMultiblockRecipe> registration;

    private SimpleMultiblockRecipe(
            RecipeRegistration<SimpleMultiblockRecipe> registration, ResourceLocation id, RecipeDraft draft) {
        super(id, draft);
        this.registration = registration;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return registration.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return registration.type();
    }

    static final class Serializer extends AbstractMultiblockRecipeSerializer<SimpleMultiblockRecipe> {

        private final RecipeRegistration<SimpleMultiblockRecipe> registration;
        private final RecipeConstraints constraints;
        private final List<ExtraRequirement> requirements;

        Serializer(
                RecipeRegistration<SimpleMultiblockRecipe> registration,
                int defaultDuration,
                RecipeConstraints constraints,
                List<ExtraRequirement> requirements) {
            super(defaultDuration);
            this.registration = registration;
            this.constraints = constraints;
            this.requirements = List.copyOf(requirements);
        }

        @Override
        protected boolean energyRequired() {
            return constraints.energyRequired();
        }

        @Override
        protected List<ExtraRequirement> extraRequirements() {
            return requirements;
        }

        @Override
        protected void validate(RecipeDraft draft, JsonObject json) {
            super.validate(draft, json);
            constraints.validate(draft);
        }

        @Override
        protected SimpleMultiblockRecipe create(ResourceLocation id, RecipeDraft draft, JsonObject json) {
            return new SimpleMultiblockRecipe(registration, id, draft);
        }

        @Override
        protected SimpleMultiblockRecipe createFromNetwork(
                ResourceLocation id, RecipeDraft draft, FriendlyByteBuf buffer) {
            return new SimpleMultiblockRecipe(registration, id, draft);
        }
    }
}
