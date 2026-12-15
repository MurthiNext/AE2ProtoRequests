package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;

public abstract class AbstractMultiblockRecipeSerializer<T extends AbstractMultiblockRecipe>
        implements RecipeSerializer<T> {

    private final int defaultDuration;

    protected AbstractMultiblockRecipeSerializer(int defaultDuration) {
        this.defaultDuration = defaultDuration;
    }

    @Override
    public final T fromJson(ResourceLocation id, JsonObject json) {
        RecipeDraft draft = DraftCodec.readJson(json, defaultDuration, extraRequirements());
        validate(draft, json);
        return create(id, draft, json);
    }

    @Override
    public final T fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        return createFromNetwork(id, DraftCodec.readNetwork(buffer), buffer);
    }

    @Override
    public final void toNetwork(FriendlyByteBuf buffer, T recipe) {
        DraftCodec.writeNetwork(buffer, recipe.toDraft());
        writeExtra(buffer, recipe);
    }

    protected void validate(RecipeDraft draft, JsonObject json) {
        if (draft.itemInputs().isEmpty() && draft.fluidInputs().isEmpty()) {
            throw new JsonSyntaxException("Recipe requires at least one input");
        }
        if (draft.itemOutputs().isEmpty() && draft.fluidOutputs().isEmpty()) {
            throw new JsonSyntaxException("Recipe requires at least one output");
        }
        if (energyRequired() && draft.energy() == null) {
            throw new JsonSyntaxException("energy is required for this recipe");
        }
    }

    protected boolean energyRequired() {
        return false;
    }

    protected List<ExtraRequirement> extraRequirements() {
        return List.of();
    }

    protected abstract T create(ResourceLocation id, RecipeDraft draft, JsonObject json);

    protected abstract T createFromNetwork(ResourceLocation id, RecipeDraft draft, FriendlyByteBuf buffer);

    protected void writeExtra(FriendlyByteBuf buffer, T recipe) {}
}
