package com.murthinext.ae2pr.core.datagen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

final class DatagenResources {

    private DatagenResources() {}

    static JsonObject readJson(ExistingFileHelper helper, ResourceLocation location, String suffix, String directory)
            throws IOException {
        try (Reader reader = helper.getResource(location, PackType.CLIENT_RESOURCES, suffix, directory)
                .openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Nullable
    static JsonObject readJsonOrNull(
            ExistingFileHelper helper, ResourceLocation location, String suffix, String directory) throws IOException {
        try {
            return readJson(helper, location, suffix, directory);
        } catch (FileNotFoundException exception) {
            return null;
        }
    }

    static InputStream open(ExistingFileHelper helper, ResourceLocation location, String suffix, String directory)
            throws IOException {
        return helper.getResource(location, PackType.CLIENT_RESOURCES, suffix, directory)
                .open();
    }
}
