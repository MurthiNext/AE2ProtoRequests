package com.murthinext.ae2pr.api.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class VboMeshUtils {

    public static final int MAX_DYNAMIC_SORT_QUADS = 16384;

    private static final int INITIAL_SORT_BUFFER_BYTES = 16384 * 6;

    private static BufferBuilder sortIndexBuffer;
    private static int sortIndexBufferBytes;

    private VboMeshUtils() {}

    @Nullable
    public static VertexBuffer upload(@Nullable BufferBuilder.RenderedBuffer rendered) {
        if (rendered == null) {
            return null;
        }
        VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vbo.bind();
        vbo.upload(rendered);
        VertexBuffer.unbind();
        return vbo;
    }

    public static void draw(RenderType layer, VertexBuffer buffer, Matrix4f modelView, Matrix4f projection) {
        layer.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            if (shader.CHUNK_OFFSET != null) {
                shader.CHUNK_OFFSET.set(0.0F, 0.0F, 0.0F);
            }
            buffer.bind();
            buffer.drawWithShader(modelView, projection, shader);
            VertexBuffer.unbind();
        }
        layer.clearRenderState();
    }

    public static void resortTranslucent(
            VertexBuffer buffer, BufferBuilder.SortState sortState, VertexSorting sorting, int vertexCount) {
        BufferBuilder builder = sortIndexBuffer(vertexCount * DefaultVertexFormat.BLOCK.getVertexSize());
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        builder.restoreSortState(sortState);
        builder.setQuadSorting(sorting);
        BufferBuilder.RenderedBuffer indexOnly = builder.endOrDiscardIfEmpty();
        if (indexOnly != null) {
            buffer.bind();
            buffer.upload(indexOnly);
            VertexBuffer.unbind();
        }
    }

    public static void closeOnRenderThread(Runnable release) {
        if (RenderSystem.isOnRenderThread()) {
            release.run();
        } else {
            RenderSystem.recordRenderCall(release::run);
        }
    }

    private static BufferBuilder sortIndexBuffer(int requiredBytes) {
        RenderSystem.assertOnRenderThread();
        // 仅索引上传仍会按顶点数切出顶点区切片，容量必须覆盖整个顶点区
        if (sortIndexBuffer == null || sortIndexBufferBytes < requiredBytes) {
            int bytes = Math.max(requiredBytes, INITIAL_SORT_BUFFER_BYTES);
            int capacity = (bytes + 5) / 6;
            sortIndexBuffer = new BufferBuilder(capacity);
            sortIndexBufferBytes = capacity * 6;
        }
        return sortIndexBuffer;
    }
}
