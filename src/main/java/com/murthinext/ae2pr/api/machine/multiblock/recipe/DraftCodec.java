package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.murthinext.ae2pr.api.util.EnergyAmount;
import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.recipe.RecipeJson;
import com.murthinext.ae2pr.api.recipe.RecipeNetwork;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

final class DraftCodec {

    private DraftCodec() {}

    static RecipeDraft readJson(JsonObject json, int defaultDuration, List<ExtraRequirement> requirements) {
        return new RecipeDraft(
                RecipeJson.readItemInputs(json, "item_inputs"),
                RecipeJson.readFluidInputs(json, "fluid_inputs"),
                RecipeJson.readItemOutputs(json, "item_outputs"),
                RecipeJson.readFluidOutputs(json, "fluid_outputs"),
                readDuration(json, defaultDuration),
                readEnergy(json),
                readModuleRequirements(json),
                readExtraRequirements(json, requirements));
    }

    static void writeNetwork(FriendlyByteBuf buffer, RecipeDraft draft) {
        RecipeNetwork.writeItemInputs(buffer, draft.itemInputs());
        RecipeNetwork.writeFluidInputs(buffer, draft.fluidInputs());
        RecipeNetwork.writeItemOutputs(buffer, draft.itemOutputs());
        RecipeNetwork.writeFluidOutputs(buffer, draft.fluidOutputs());
        buffer.writeVarInt(draft.duration());
        writeEnergy(buffer, draft.energy());
        writeModuleRequirements(buffer, draft.moduleRequirements());
        writeExtraRequirements(buffer, draft.extraRequirements());
    }

    static RecipeDraft readNetwork(FriendlyByteBuf buffer) {
        return new RecipeDraft(
                RecipeNetwork.readItemInputs(buffer),
                RecipeNetwork.readFluidInputs(buffer),
                RecipeNetwork.readItemOutputs(buffer),
                RecipeNetwork.readFluidOutputs(buffer),
                buffer.readVarInt(),
                readEnergy(buffer),
                readModuleRequirements(buffer),
                readExtraRequirements(buffer));
    }

    private static int readDuration(JsonObject json, int defaultDuration) {
        int duration = GsonHelper.getAsInt(json, "duration", defaultDuration);
        if (duration < 1) {
            throw new JsonSyntaxException("duration must be >= 1");
        }
        return duration;
    }

    @Nullable
    private static Double readEnergy(JsonObject json) {
        if (!json.has("energy")) {
            return null;
        }
        double energy = GsonHelper.getAsDouble(json, "energy");
        if (!Double.isFinite(energy) || energy < 0 || energy > EnergyAmount.MAX) {
            throw new JsonSyntaxException("energy must be a finite number in [0, Long.MAX_VALUE]");
        }
        return energy;
    }

    private static List<ModuleRequirement> readModuleRequirements(JsonObject json) {
        List<ModuleRequirement> requirements = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "module_requirements", new JsonArray())) {
            JsonObject entry = element.getAsJsonObject();
            ResourceLocation moduleId = ResourceLocation.parse(GsonHelper.getAsString(entry, "module"));
            ModuleType type = ModuleType.byId(moduleId);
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

    private static Map<String, Integer> readExtraRequirements(JsonObject json, List<ExtraRequirement> requirements) {
        Map<String, Integer> values = new LinkedHashMap<>();
        for (ExtraRequirement requirement : requirements) {
            values.put(requirement.key(), requirement.read(json));
        }
        return values;
    }

    private static void writeEnergy(FriendlyByteBuf buffer, @Nullable Double energy) {
        buffer.writeBoolean(energy != null);
        if (energy != null) {
            buffer.writeDouble(energy);
        }
    }

    @Nullable
    private static Double readEnergy(FriendlyByteBuf buffer) {
        return buffer.readBoolean() ? buffer.readDouble() : null;
    }

    private static void writeModuleRequirements(FriendlyByteBuf buffer, List<ModuleRequirement> requirements) {
        buffer.writeVarInt(requirements.size());
        for (ModuleRequirement requirement : requirements) {
            buffer.writeResourceLocation(requirement.type().id());
            buffer.writeVarInt(requirement.minLevel());
        }
    }

    private static List<ModuleRequirement> readModuleRequirements(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<ModuleRequirement> requirements = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ResourceLocation moduleId = buffer.readResourceLocation();
            ModuleType type = ModuleType.byId(moduleId);
            if (type == null) {
                throw new IllegalArgumentException("Unknown module: " + moduleId);
            }
            requirements.add(new ModuleRequirement(type, buffer.readVarInt()));
        }
        return requirements;
    }

    private static void writeExtraRequirements(FriendlyByteBuf buffer, Map<String, Integer> requirements) {
        buffer.writeVarInt(requirements.size());
        for (Map.Entry<String, Integer> entry : requirements.entrySet()) {
            buffer.writeUtf(entry.getKey());
            buffer.writeVarInt(entry.getValue());
        }
    }

    private static Map<String, Integer> readExtraRequirements(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        Map<String, Integer> requirements = new LinkedHashMap<>(size);
        for (int i = 0; i < size; i++) {
            requirements.put(buffer.readUtf(), buffer.readVarInt());
        }
        return requirements;
    }
}
