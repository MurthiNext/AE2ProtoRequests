package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.util.Objects;
import net.minecraft.util.GsonHelper;

public record ExtraRequirement(String key, int defaultValue) {

    public ExtraRequirement {
        Objects.requireNonNull(key, "Requirement key");
        if (key.isBlank()) {
            throw new IllegalArgumentException("Requirement key must not be blank");
        }
        if (defaultValue < 0) {
            throw new IllegalArgumentException("Requirement default must be >= 0: " + key);
        }
    }

    public int read(JsonObject json) {
        int value = GsonHelper.getAsInt(json, key, defaultValue);
        if (value < 0) {
            throw new JsonSyntaxException(key + " must be >= 0");
        }
        return value;
    }
}
