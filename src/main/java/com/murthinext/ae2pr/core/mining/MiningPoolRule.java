package com.murthinext.ae2pr.core.mining;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

record MiningPoolRule(
        ResourceLocation dimension,
        boolean replaceMode,
        @Nullable MiningStratum stratum,
        boolean replaceAutoScan,
        List<EntrySpec> entries,
        List<OverrideSpec> overrides,
        List<String> excludes) {

    record EntrySpec(
            ResourceLocation blockId,
            double weight,
            int minY,
            int maxY,
            int peakY,
            int plateau,
            boolean trapezoid,
            Set<ResourceLocation> biomes) {}

    record OverrideSpec(
            ResourceLocation blockId,
            @Nullable ResourceLocation overrideLootItem,
            int enrichmentMin,
            int enrichmentMax,
            double weightMultiplier) {}

    @Nullable
    static MiningPoolRule parse(JsonObject json) {
        if (!json.has("dimension") || !json.get("dimension").isJsonPrimitive()) {
            return null;
        }
        ResourceLocation dimension =
                ResourceLocation.tryParse(json.get("dimension").getAsString());
        if (dimension == null) {
            return null;
        }
        String mode = json.has("mode") ? json.get("mode").getAsString().toLowerCase(Locale.ROOT) : "merge";
        boolean replaceMode = "replace".equals(mode);
        MiningStratum stratum =
                json.has("stratum") ? MiningStratum.byId(json.get("stratum").getAsString()) : null;
        boolean replaceAutoScan =
                json.has("replace_auto_scan") && json.get("replace_auto_scan").getAsBoolean();

        List<EntrySpec> entries = new ArrayList<>();
        if (json.has("entries") && json.get("entries").isJsonArray()) {
            JsonArray arr = json.getAsJsonArray("entries");
            for (JsonElement element : arr) {
                if (!element.isJsonObject()) {
                    continue;
                }
                EntrySpec spec = parseEntry(element.getAsJsonObject());
                if (spec != null) {
                    entries.add(spec);
                }
            }
        }

        List<OverrideSpec> overrides = new ArrayList<>();
        if (json.has("overrides") && json.get("overrides").isJsonArray()) {
            JsonArray arr = json.getAsJsonArray("overrides");
            for (JsonElement element : arr) {
                if (!element.isJsonObject()) {
                    continue;
                }
                OverrideSpec spec = parseOverride(element.getAsJsonObject());
                if (spec != null) {
                    overrides.add(spec);
                }
            }
        }

        List<String> excludes = new ArrayList<>();
        if (json.has("exclude") && json.get("exclude").isJsonArray()) {
            JsonArray arr = json.getAsJsonArray("exclude");
            for (JsonElement element : arr) {
                if (element.isJsonPrimitive()) {
                    String raw = element.getAsString().trim();
                    if (!raw.isEmpty()) {
                        excludes.add(raw);
                    }
                }
            }
        }

        return new MiningPoolRule(
                dimension,
                replaceMode,
                stratum,
                replaceAutoScan,
                List.copyOf(entries),
                List.copyOf(overrides),
                List.copyOf(excludes));
    }

    @Nullable
    private static EntrySpec parseEntry(JsonObject obj) {
        if (!obj.has("block")) {
            return null;
        }
        ResourceLocation blockId = ResourceLocation.tryParse(obj.get("block").getAsString());
        if (blockId == null) {
            return null;
        }
        double weight = obj.has("weight") ? Math.max(0.0D, obj.get("weight").getAsDouble()) : 10.0D;
        int minY = obj.has("min_y") ? obj.get("min_y").getAsInt() : -64;
        int maxY = obj.has("max_y") ? obj.get("max_y").getAsInt() : 320;
        int peakY = obj.has("peak_y") ? obj.get("peak_y").getAsInt() : (minY + maxY) / 2;
        int plateau = obj.has("plateau") ? Math.max(0, obj.get("plateau").getAsInt()) : 0;
        boolean trapezoid = obj.has("trapezoid") && obj.get("trapezoid").getAsBoolean();
        Set<ResourceLocation> biomes = new LinkedHashSet<>();
        if (obj.has("biomes") && obj.get("biomes").isJsonArray()) {
            for (JsonElement element : obj.getAsJsonArray("biomes")) {
                if (element.isJsonPrimitive()) {
                    ResourceLocation biomeId = ResourceLocation.tryParse(element.getAsString());
                    if (biomeId != null) {
                        biomes.add(biomeId);
                    }
                }
            }
        }
        return new EntrySpec(blockId, weight, minY, maxY, peakY, plateau, trapezoid, Set.copyOf(biomes));
    }

    @Nullable
    private static OverrideSpec parseOverride(JsonObject obj) {
        if (!obj.has("block")) {
            return null;
        }
        ResourceLocation blockId = ResourceLocation.tryParse(obj.get("block").getAsString());
        if (blockId == null) {
            return null;
        }
        ResourceLocation lootItem = obj.has("override_loot_item")
                ? ResourceLocation.tryParse(obj.get("override_loot_item").getAsString())
                : null;
        int enrichmentMin = obj.has("enrichment_min")
                ? Math.max(0, obj.get("enrichment_min").getAsInt())
                : 0;
        int enrichmentMax = obj.has("enrichment_max")
                ? Math.max(0, obj.get("enrichment_max").getAsInt())
                : 0;
        double weightMul = obj.has("weight_multiplier")
                ? Math.max(0.0D, obj.get("weight_multiplier").getAsDouble())
                : 1.0D;
        return new OverrideSpec(blockId, lootItem, enrichmentMin, enrichmentMax, weightMul);
    }
}
