package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.Ids;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * 流体贴图：基础 still/flow 来源与叠加图层。
 * 声明额外图层后改用 datagen 烘焙的合成贴图，基础层按材料色着色，额外图层保持原色。
 */
public record FluidTextures(
        String fluidId, String sourceStill, String sourceFlowing, List<ResourceLocation> extraLayers) {

    public FluidTextures {
        extraLayers = List.copyOf(extraLayers);
    }

    public boolean layered() {
        return !extraLayers.isEmpty();
    }

    public ResourceLocation stillSource() {
        return texture(sourceStill);
    }

    public ResourceLocation flowingSource() {
        return texture(sourceFlowing);
    }

    public ResourceLocation still() {
        return layered() ? composite("still") : stillSource();
    }

    public ResourceLocation flowing() {
        return layered() ? composite("flow") : flowingSource();
    }

    private ResourceLocation composite(String suffix) {
        return Ids.of("block/fluid/" + fluidId + "_" + suffix);
    }

    private static ResourceLocation texture(String id) {
        return id.indexOf(':') >= 0 ? ResourceLocation.parse(id) : Ids.of(id);
    }
}
