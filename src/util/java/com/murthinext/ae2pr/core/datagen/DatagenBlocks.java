package com.murthinext.ae2pr.core.datagen;

import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

final class DatagenBlocks {

    record Entry(ResourceLocation id, Block block, @Nullable BlockSet<?> def) {
        String path() {
            return id.getPath();
        }
    }

    private DatagenBlocks() {}

    static void forEach(Consumer<Entry> consumer) {
        for (RegistryObject<Block> registryObject : ModBlocks.BLOCKS.getEntries()) {
            ResourceLocation id = registryObject.getId();
            consumer.accept(new Entry(id, registryObject.get(), ModBlocks.byId(id.getPath())));
        }
    }

    static boolean isAssemblyLineBlock(String path) {
        return path.startsWith("crystal_assembly_line_");
    }

    static String modelRelativePath(String path) {
        return isAssemblyLineBlock(path) ? "crystal_assembly_line/" + path : path;
    }
}
