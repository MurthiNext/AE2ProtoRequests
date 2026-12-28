package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.murthinext.ae2pr.api.multiblock.StructureDiagnostic;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SingleThreadedRandomSource;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
final class GhostPreviewMesh extends RenderStateShard implements AutoCloseable {

    static final GhostPreviewMesh EMPTY = new GhostPreviewMesh(null, null, null, 0);

    private static final int INITIAL_CAPACITY = 65536;
    private static final int MAX_DYNAMIC_SORT_QUADS = 16384;
    private static final float SORT_MOVE_SQ_THRESHOLD = 0.0625F;
    private static final int MIN_BLOCK_LIGHT = 12;
    private static final int MIN_SKY_LIGHT = 14;

    private static final RenderType GHOST_DEPTH_PREPASS = RenderType.create(
            "ae2pr_ghost_depth_prepass",
            DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setLightmapState(LIGHTMAP)
                    .setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
                    .setTextureState(BLOCK_SHEET_MIPPED)
                    .setTransparencyState(NO_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(DEPTH_WRITE)
                    .createCompositeState(false));

    private static final RenderType GHOST_OPAQUE_COLOR = RenderType.create(
            "ae2pr_ghost_opaque_color",
            DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setLightmapState(LIGHTMAP)
                    .setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
                    .setTextureState(BLOCK_SHEET_MIPPED)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(EQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType GHOST_TRANSLUCENT_COLOR = RenderType.create(
            "ae2pr_ghost_translucent_color",
            DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setLightmapState(LIGHTMAP)
                    .setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
                    .setTextureState(BLOCK_SHEET_MIPPED)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static BufferBuilder opaqueBuilder;
    private static BufferBuilder translucentBuilder;
    private static BufferBuilder sortIndexBuilder;

    @Nullable
    private final VertexBuffer opaqueVbo;

    @Nullable
    private final VertexBuffer translucentVbo;

    @Nullable
    private final BufferBuilder.SortState translucentSortState;

    private final int translucentQuadCount;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private float lastSortCamX;
    private float lastSortCamY;
    private float lastSortCamZ;
    private boolean hasSortPos;

    private GhostPreviewMesh(
            @Nullable VertexBuffer opaqueVbo,
            @Nullable VertexBuffer translucentVbo,
            @Nullable BufferBuilder.SortState translucentSortState,
            int translucentQuadCount) {
        super("ae2pr_ghost_preview_mesh", () -> {}, () -> {});
        this.opaqueVbo = opaqueVbo;
        this.translucentVbo = translucentVbo;
        this.translucentSortState = translucentSortState;
        this.translucentQuadCount = translucentQuadCount;
    }

    static GhostPreviewMesh bake(
            ClientLevel level,
            BlockPos anchor,
            StructureDiagnostic diagnostic,
            Map<BlockPos, BlockState> previewStates) {
        RenderSystem.assertOnRenderThread();
        Map<BlockPos, BlockState> missingBlocks = new LinkedHashMap<>();
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() != StructureDiagnostic.CellStatus.MISSING) {
                continue;
            }
            BlockPos pos = cell.pos();
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) {
                continue;
            }
            BlockState previewState = previewStates.get(pos);
            if (previewState != null && !previewState.isAir()) {
                missingBlocks.put(pos, previewState);
            }
        }
        if (missingBlocks.isEmpty()) {
            return EMPTY;
        }

        Minecraft minecraft = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = minecraft.getBlockRenderer();
        ModelBlockRenderer modelRenderer = dispatcher.getModelRenderer();
        GhostBlockAccess access = new GhostBlockAccess(level, missingBlocks);
        PoseStack poseStack = new PoseStack();
        RandomSource random = new SingleThreadedRandomSource(0L);

        BufferBuilder opaque = opaqueBuffer();
        BufferBuilder translucent = translucentBuffer();
        opaque.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        translucent.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);

        int anchorX = anchor.getX();
        int anchorY = anchor.getY();
        int anchorZ = anchor.getZ();

        ModelBlockRenderer.enableCaching();
        try {
            for (Map.Entry<BlockPos, BlockState> entry : missingBlocks.entrySet()) {
                BlockPos pos = entry.getKey();
                BlockState state = entry.getValue();
                if (state.getRenderShape() != RenderShape.MODEL) {
                    continue;
                }
                BakedModel model = dispatcher.getBlockModel(state);
                ModelData modelData = model.getModelData(access, pos, state, ModelData.EMPTY);
                long seed = state.getSeed(pos);
                random.setSeed(seed);
                ChunkRenderTypeSet renderTypes = model.getRenderTypes(state, random, modelData);
                boolean fullOpaque = state.canOcclude() && state.isSolidRender(access, pos);

                poseStack.pushPose();
                poseStack.translate(pos.getX() - anchorX, pos.getY() - anchorY, pos.getZ() - anchorZ);
                for (RenderType layer : renderTypes) {
                    BufferBuilder target = (fullOpaque && layer == RenderType.solid()) ? opaque : translucent;
                    modelRenderer.tesselateWithoutAO(
                            access,
                            model,
                            state,
                            pos,
                            poseStack,
                            target,
                            true,
                            random,
                            seed,
                            OverlayTexture.NO_OVERLAY,
                            modelData,
                            layer);
                }
                poseStack.popPose();
            }
        } catch (Throwable throwable) {
            opaque.discard();
            translucent.discard();
            throw throwable;
        } finally {
            ModelBlockRenderer.clearCache();
        }

        BufferBuilder.RenderedBuffer opaqueRendered = opaque.endOrDiscardIfEmpty();
        VertexBuffer uploadedOpaque = uploadBuffer(opaqueRendered);

        BufferBuilder.SortState sortState = null;
        if (!translucent.isCurrentBatchEmpty()) {
            translucent.setQuadSorting(VertexSorting.ORTHOGRAPHIC_Z);
            sortState = translucent.getSortState();
        }
        BufferBuilder.RenderedBuffer translucentRendered = translucent.endOrDiscardIfEmpty();
        int translucentQuads =
                translucentRendered != null ? translucentRendered.drawState().vertexCount() / 4 : 0;
        VertexBuffer uploadedTranslucent = uploadBuffer(translucentRendered);

        if (uploadedOpaque == null && uploadedTranslucent == null) {
            return EMPTY;
        }
        return new GhostPreviewMesh(uploadedOpaque, uploadedTranslucent, sortState, translucentQuads);
    }

    boolean isEmpty() {
        return opaqueVbo == null && translucentVbo == null;
    }

    void render(Matrix4f modelView, Matrix4f projection, float relCamX, float relCamY, float relCamZ, float alpha) {
        if (closed.get() || isEmpty() || alpha <= 0.004F) {
            return;
        }
        float clampedAlpha = Mth.clamp(alpha, 0.0F, 1.0F);
        try {
            if (opaqueVbo != null && !opaqueVbo.isInvalid()) {
                // 两遍渲染：先写入前表面深度，再按 GL_EQUAL 统一半透明着色，避免内部重叠糊成一团
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                drawLayer(GHOST_DEPTH_PREPASS, opaqueVbo, modelView, projection);

                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, clampedAlpha);
                drawLayer(GHOST_OPAQUE_COLOR, opaqueVbo, modelView, projection);
            }
            if (translucentVbo != null && !translucentVbo.isInvalid()) {
                resortTranslucentIfNeeded(translucentVbo, relCamX, relCamY, relCamZ);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, clampedAlpha * 0.92F);
                drawLayer(GHOST_TRANSLUCENT_COLOR, translucentVbo, modelView, projection);
            }
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private void resortTranslucentIfNeeded(VertexBuffer buffer, float relCamX, float relCamY, float relCamZ) {
        if (translucentSortState == null
                || translucentQuadCount <= 1
                || translucentQuadCount > MAX_DYNAMIC_SORT_QUADS) {
            return;
        }
        if (hasSortPos) {
            float dx = relCamX - lastSortCamX;
            float dy = relCamY - lastSortCamY;
            float dz = relCamZ - lastSortCamZ;
            if (dx * dx + dy * dy + dz * dz < SORT_MOVE_SQ_THRESHOLD) {
                return;
            }
        }
        lastSortCamX = relCamX;
        lastSortCamY = relCamY;
        lastSortCamZ = relCamZ;
        hasSortPos = true;

        BufferBuilder builder = sortIndexBuffer();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        builder.restoreSortState(translucentSortState);
        builder.setQuadSorting(VertexSorting.byDistance(relCamX, relCamY, relCamZ));
        BufferBuilder.RenderedBuffer indexOnly = builder.endOrDiscardIfEmpty();
        if (indexOnly != null) {
            buffer.bind();
            buffer.upload(indexOnly);
            VertexBuffer.unbind();
        }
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

    @Nullable
    private static VertexBuffer uploadBuffer(@Nullable BufferBuilder.RenderedBuffer rendered) {
        if (rendered == null) {
            return null;
        }
        VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vbo.bind();
        vbo.upload(rendered);
        VertexBuffer.unbind();
        return vbo;
    }

    private static BufferBuilder opaqueBuffer() {
        if (opaqueBuilder == null) {
            opaqueBuilder = new BufferBuilder(INITIAL_CAPACITY);
        }
        return opaqueBuilder;
    }

    private static BufferBuilder translucentBuffer() {
        if (translucentBuilder == null) {
            translucentBuilder = new BufferBuilder(INITIAL_CAPACITY);
        }
        return translucentBuilder;
    }

    private static BufferBuilder sortIndexBuffer() {
        if (sortIndexBuilder == null) {
            sortIndexBuilder = new BufferBuilder(16384);
        }
        return sortIndexBuilder;
    }

    @Override
    public void close() {
        if (this == EMPTY || !closed.compareAndSet(false, true)) {
            return;
        }
        Runnable release = () -> {
            if (opaqueVbo != null) {
                opaqueVbo.close();
            }
            if (translucentVbo != null) {
                translucentVbo.close();
            }
        };
        if (RenderSystem.isOnRenderThread()) {
            release.run();
        } else {
            RenderSystem.recordRenderCall(release::run);
        }
    }

    // 合并真实世界与待搭建预览方块的视图：使连接纹理自然衔接且隐藏贴合面
    private static final class GhostBlockAccess implements BlockAndTintGetter {

        private final ClientLevel level;
        private final Map<BlockPos, BlockState> missingBlocks;

        private GhostBlockAccess(ClientLevel level, Map<BlockPos, BlockState> missingBlocks) {
            this.level = level;
            this.missingBlocks = missingBlocks;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState ghost = missingBlocks.get(pos);
            return ghost != null ? ghost : level.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return missingBlocks.containsKey(pos) ? null : level.getBlockEntity(pos);
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return level.getShade(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return level.getLightEngine();
        }

        @Override
        public int getBrightness(LightLayer lightType, BlockPos pos) {
            int floor = lightType == LightLayer.SKY ? MIN_SKY_LIGHT : MIN_BLOCK_LIGHT;
            return Math.max(floor, level.getBrightness(lightType, pos));
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return level.getBlockTint(pos, resolver);
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }
}
