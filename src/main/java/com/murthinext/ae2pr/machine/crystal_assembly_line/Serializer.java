package com.murthinext.ae2pr.machine.crystal_assembly_line;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.recipe.AbstractMultiblockRecipeSerializer;
import com.murthinext.ae2pr.api.recipe.RecipeDraft;
import com.murthinext.ae2pr.core.registry.ModModules;
import com.murthinext.ae2pr.machine.crystal_assembly_line.CrystalAssemblyLine.Recipe;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

final class Serializer extends AbstractMultiblockRecipeSerializer<Recipe> {

    Serializer() {
        super(100);
    }

    @Override
    protected boolean energyRequired() {
        return true;
    }

    @Override
    protected void validate(RecipeDraft draft, JsonObject json) {
        super.validate(draft, json);
        if (draft.itemOutputs().isEmpty()) {
            throw new JsonSyntaxException("Recipe requires at least one item output");
        }
        if (!draft.fluidOutputs().isEmpty()) {
            throw new JsonSyntaxException("Crystal assembly line does not support fluid outputs");
        }
    }

    @Override
    protected Recipe create(ResourceLocation id, RecipeDraft draft, JsonObject json) {
        return new Recipe(id, draft, readModules(json));
    }

    @Override
    protected Recipe createFromNetwork(ResourceLocation id, RecipeDraft draft, FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<ModuleRequirement> requirements = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ResourceLocation moduleId = buffer.readResourceLocation();
            ModuleType type = ModModules.byId(moduleId);
            if (type == null) {
                throw new IllegalArgumentException("Unknown module: " + moduleId);
            }
            requirements.add(new ModuleRequirement(type, buffer.readVarInt()));
        }
        return new Recipe(id, draft, requirements);
    }

    @Override
    protected void writeExtra(FriendlyByteBuf buffer, Recipe recipe) {
        List<ModuleRequirement> requirements = recipe.getModuleRequirements();
        buffer.writeVarInt(requirements.size());
        for (ModuleRequirement requirement : requirements) {
            buffer.writeResourceLocation(requirement.type().id());
            buffer.writeVarInt(requirement.minLevel());
        }
    }

    private static List<ModuleRequirement> readModules(JsonObject json) {
        List<ModuleRequirement> requirements = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "module_requirements", new JsonArray())) {
            JsonObject entry = element.getAsJsonObject();
            ResourceLocation moduleId = ResourceLocation.parse(GsonHelper.getAsString(entry, "module"));
            ModuleType type = ModModules.byId(moduleId);
            if (type == null) {
                throw new JsonSyntaxException("Unknown module: " + moduleId);
            }
            if (!seen.add(moduleId)) {
                throw new JsonSyntaxException("Duplicate module requirement: " + moduleId);
            }
            int minLevel = GsonHelper.getAsInt(entry, "min_level", 1);
            if (minLevel < 1) {
                throw new JsonSyntaxException("module_requirements min_level must be >= 1");
            }
            requirements.add(new ModuleRequirement(type, minLevel));
        }
        return requirements;
    }
}
