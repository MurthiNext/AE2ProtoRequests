package com.murthinext.ae2pr.api.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.murthinext.ae2pr.api.Log;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import org.jetbrains.annotations.Nullable;

public record MiningHeightRange(int minY, int maxY, int peakY, int plateau, boolean trapezoid) {

    private static final int FALLBACK_HEIGHT_SAMPLES = 256;

    public static MiningHeightRange fullWorld(ServerLevel level) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        return new MiningHeightRange(minY, maxY, (minY + maxY) / 2, 0, false);
    }

    @Nullable
    public static MiningHeightRange parse(
            @Nullable HeightRangePlacement placement, WorldGenerationContext genContext, ServerLevel level) {
        if (placement == null) {
            return null;
        }
        Optional<JsonElement> encoded = HeightRangePlacement.CODEC
                .encodeStart(JsonOps.INSTANCE, placement)
                .result();
        if (encoded.isEmpty() || !encoded.get().isJsonObject()) {
            return null;
        }
        JsonElement heightJson = encoded.get().getAsJsonObject().get("height");
        if (heightJson == null) {
            return null;
        }
        return parseJson(heightJson, genContext, level);
    }

    @Nullable
    public static MiningHeightRange parseJson(
            JsonElement heightJson, WorldGenerationContext genContext, ServerLevel level) {
        if (heightJson.isJsonObject()) {
            JsonObject obj = heightJson.getAsJsonObject();
            String type = obj.has("type") ? obj.get("type").getAsString() : "";
            if (obj.has("min_inclusive") && obj.has("max_inclusive")) {
                Optional<VerticalAnchor> minAnchor = VerticalAnchor.CODEC
                        .parse(JsonOps.INSTANCE, obj.get("min_inclusive"))
                        .result();
                Optional<VerticalAnchor> maxAnchor = VerticalAnchor.CODEC
                        .parse(JsonOps.INSTANCE, obj.get("max_inclusive"))
                        .result();
                if (minAnchor.isPresent() && maxAnchor.isPresent()) {
                    int minY = minAnchor.get().resolveY(genContext);
                    int maxY = maxAnchor.get().resolveY(genContext);
                    if (maxY < minY) {
                        return null;
                    }
                    boolean trapezoid = type.contains("trapezoid");
                    int plateau =
                            obj.has("plateau") ? Math.max(0, obj.get("plateau").getAsInt()) : 0;
                    int peakY = (minY + maxY) / 2;
                    return new MiningHeightRange(minY, maxY, peakY, plateau, trapezoid);
                }
            }
        }
        Optional<HeightProvider> provider =
                HeightProvider.CODEC.parse(JsonOps.INSTANCE, heightJson).result();
        if (provider.isEmpty()) {
            return null;
        }
        return sampleProvider(provider.get(), genContext, level);
    }

    @Nullable
    public static MiningHeightRange sampleProvider(
            HeightProvider provider, WorldGenerationContext genContext, ServerLevel level) {
        try {
            RandomSource random = RandomSource.create(42L);
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            long sum = 0L;
            for (int i = 0; i < FALLBACK_HEIGHT_SAMPLES; i++) {
                int sampled = provider.sample(random, genContext);
                minY = Math.min(minY, sampled);
                maxY = Math.max(maxY, sampled);
                sum += sampled;
            }
            int peakY = (int) (sum / FALLBACK_HEIGHT_SAMPLES);
            int clampedMin = Math.max(minY, level.getMinBuildHeight());
            int clampedMax = Math.min(maxY, level.getMaxBuildHeight() - 1);
            if (clampedMax < clampedMin) {
                return null;
            }
            return new MiningHeightRange(clampedMin, clampedMax, peakY, 0, false);
        } catch (RuntimeException exception) {
            Log.LOGGER.debug("Failed to sample HeightProvider during ore scan", exception);
            return null;
        }
    }
}
