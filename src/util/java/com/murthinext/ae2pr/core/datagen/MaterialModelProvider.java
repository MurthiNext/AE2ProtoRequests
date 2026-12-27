package com.murthinext.ae2pr.core.datagen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.murthinext.ae2pr.api.material.Form;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialForm;
import com.murthinext.ae2pr.api.material.MaterialItem;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.client.model.generators.ItemModelBuilder;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.minecraftforge.common.data.ExistingFileHelper;

/**
 * 由材料形态生成物品模型；有流体的材料同时生成无方块桶模型。
 * 材料声明的额外图层会在纹理集图层之后依次追加。
 */
public final class MaterialModelProvider extends ItemModelProvider {

    public MaterialModelProvider(PackOutput output, String modId, ExistingFileHelper existingFileHelper) {
        super(output, modId, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        for (Material material : ModMaterials.ALL) {
            for (MaterialForm form : material.forms()) {
                if (form.origin() instanceof MaterialForm.Origin.Own own
                        && own.item().get() instanceof MaterialItem) {
                    registerMaterialModel(material, form.form());
                }
            }
            material.fluid()
                    .ifPresent(fluid -> getBuilder(fluid.id() + "_bucket")
                            .parent(new ModelFile.UncheckedModelFile("forge:item/bucket"))
                            .customLoader(DynamicFluidContainerModelBuilder::begin)
                            .fluid(fluid.source().get()));
        }
    }

    private void registerMaterialModel(Material material, Form form) {
        ResourceLocation parent = modLoc("item/material_sets/" + material.modelSet(form) + "/" + form.suffix());
        ItemModelBuilder builder = withExistingParent(form.itemId(material.id()), parent);
        List<ResourceLocation> layers = material.extraLayers(form);
        if (!layers.isEmpty()) {
            appendExtraLayers(builder, layers, layerCount(parent));
        }
    }

    private static void appendExtraLayers(ItemModelBuilder builder, List<ResourceLocation> layers, int baseLayers) {
        for (int index = 0; index < layers.size(); index++) {
            builder.texture("layer" + (baseLayers + index), layers.get(index));
        }
    }

    private int layerCount(ResourceLocation parent) {
        try (InputStream stream = existingFileHelper
                .getResource(parent, PackType.CLIENT_RESOURCES, ".json", "models")
                .open()) {
            JsonObject textures = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject()
                    .getAsJsonObject("textures");
            int layers = 0;
            for (String key : textures.keySet()) {
                if (key.startsWith("layer")) {
                    layers = Math.max(layers, Integer.parseInt(key.substring("layer".length())) + 1);
                }
            }
            return layers;
        } catch (IOException e) {
            throw new IllegalStateException("Missing material model " + parent + " for extra layers", e);
        }
    }
}
