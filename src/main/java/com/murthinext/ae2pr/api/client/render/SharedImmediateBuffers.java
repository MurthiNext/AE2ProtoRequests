package com.murthinext.ae2pr.api.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public final class SharedImmediateBuffers {

    private final int capacity;

    @Nullable
    private MultiBufferSource.BufferSource shared;

    public SharedImmediateBuffers(int capacity) {
        this.capacity = capacity;
    }

    public MultiBufferSource.BufferSource get() {
        RenderSystem.assertOnRenderThread();
        if (shared == null) {
            shared = MultiBufferSource.immediate(new BufferBuilder(capacity));
        }
        return shared;
    }
}
