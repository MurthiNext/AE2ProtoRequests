package com.murthinext.ae2pr.client.render.scene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.lang.ref.Cleaner;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
final class SceneMesh implements AutoCloseable {

    private static final Cleaner CLEANER = Cleaner.create();
    private static final int MAX_DYNAMIC_SORT_QUADS = 16384;
    private static final float SORT_DOT_THRESHOLD = 0.995F;
    private static final List<RenderType> OPAQUE_LAYERS =
            List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.tripwire());

    private static BufferBuilder sortIndexBuffer;

    private final State state;
    private final Cleaner.Cleanable cleanable;

    @Nullable
    private final BufferBuilder.SortState translucentSortState;

    private final int translucentQuadCount;
    private final TextureAtlasSprite[] animatedSprites;
    private float lastSortDirX;
    private float lastSortDirY;
    private float lastSortDirZ;
    private boolean hasSortDir;

    SceneMesh(
            Map<RenderType, VertexBuffer> buffers,
            @Nullable BufferBuilder.SortState translucentSortState,
            int translucentQuadCount,
            TextureAtlasSprite[] animatedSprites) {
        this.state = new State(buffers);
        this.cleanable = CLEANER.register(this, this.state);
        this.translucentSortState = translucentSortState;
        this.translucentQuadCount = translucentQuadCount;
        this.animatedSprites = animatedSprites;
    }

    void drawOpaque(Matrix4f modelView, Matrix4f projection) {
        if (state.closed.get()) {
            return;
        }
        for (RenderType layer : OPAQUE_LAYERS) {
            VertexBuffer buffer = state.buffers.get(layer);
            if (buffer != null && !buffer.isInvalid()) {
                drawLayer(layer, buffer, modelView, projection);
            }
        }
    }

    void drawTranslucent(Matrix4f modelView, Matrix4f projection) {
        if (state.closed.get()) {
            return;
        }
        RenderType layer = RenderType.translucent();
        VertexBuffer buffer = state.buffers.get(layer);
        if (buffer == null || buffer.isInvalid()) {
            return;
        }
        resortTranslucentIfNeeded(buffer, modelView);
        drawLayer(layer, buffer, modelView, projection);
    }

    void forEachAnimatedSprite(Consumer<TextureAtlasSprite> consumer) {
        for (TextureAtlasSprite sprite : animatedSprites) {
            consumer.accept(sprite);
        }
    }

    private void resortTranslucentIfNeeded(VertexBuffer buffer, Matrix4f modelView) {
        if (translucentSortState == null
                || translucentQuadCount <= 1
                || translucentQuadCount > MAX_DYNAMIC_SORT_QUADS) {
            return;
        }
        float dx = -modelView.m02();
        float dy = -modelView.m12();
        float dz = -modelView.m22();
        float lengthSq = dx * dx + dy * dy + dz * dz;
        if (lengthSq < 1.0E-8F) {
            return;
        }
        float invLength = (float) (1.0 / Math.sqrt(lengthSq));
        dx *= invLength;
        dy *= invLength;
        dz *= invLength;
        if (hasSortDir && dx * lastSortDirX + dy * lastSortDirY + dz * lastSortDirZ >= SORT_DOT_THRESHOLD) {
            return;
        }
        lastSortDirX = dx;
        lastSortDirY = dy;
        lastSortDirZ = dz;
        hasSortDir = true;

        float sortX = dx;
        float sortY = dy;
        float sortZ = dz;
        BufferBuilder builder = sortIndexBuffer();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        builder.restoreSortState(translucentSortState);
        builder.setQuadSorting(
                VertexSorting.byDistance(point -> point.x() * sortX + point.y() * sortY + point.z() * sortZ));
        BufferBuilder.RenderedBuffer indexOnly = builder.endOrDiscardIfEmpty();
        if (indexOnly != null) {
            buffer.bind();
            buffer.upload(indexOnly);
            VertexBuffer.unbind();
        }
    }

    private static BufferBuilder sortIndexBuffer() {
        RenderSystem.assertOnRenderThread();
        if (sortIndexBuffer == null) {
            sortIndexBuffer = new BufferBuilder(16384);
        }
        return sortIndexBuffer;
    }

    private static void drawLayer(RenderType layer, VertexBuffer buffer, Matrix4f modelView, Matrix4f projection) {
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

    @Override
    public void close() {
        cleanable.clean();
    }

    private static final class State implements Runnable {

        private final Map<RenderType, VertexBuffer> buffers;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private State(Map<RenderType, VertexBuffer> buffers) {
            this.buffers = buffers;
        }

        @Override
        public void run() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            Runnable release = () -> {
                for (VertexBuffer buffer : buffers.values()) {
                    buffer.close();
                }
                buffers.clear();
            };
            if (RenderSystem.isOnRenderThread()) {
                release.run();
            } else {
                RenderSystem.recordRenderCall(release::run);
            }
        }
    }
}
