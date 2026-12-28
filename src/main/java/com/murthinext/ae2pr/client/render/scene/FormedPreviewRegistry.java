package com.murthinext.ae2pr.client.render.scene;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
final class FormedPreviewRegistry {

    private static final Map<Block, FormedPreviewRenderer> RENDERERS = new IdentityHashMap<>();

    private FormedPreviewRegistry() {}

    static void register(Block controller, FormedPreviewRenderer renderer) {
        RENDERERS.put(Objects.requireNonNull(controller, "controller"), Objects.requireNonNull(renderer, "renderer"));
    }

    @Nullable
    static FormedPreviewRenderer of(Block controller) {
        return RENDERERS.get(controller);
    }
}
