package com.murthinext.ae2pr.client.render.scene;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.murthinext.ae2pr.api.client.ctm.CTMBakedModel;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SingleThreadedRandomSource;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
final class SceneMeshBaker {

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int INITIAL_BUFFER_CAPACITY = 65536;
    private static final int CANCEL_CHECK_MASK = 255;

    static final class BufferPack {

        private final Map<RenderType, BufferBuilder> builders = new Reference2ObjectLinkedOpenHashMap<>();

        BufferPack() {
            for (RenderType layer : RenderType.chunkBufferLayers()) {
                builders.put(layer, new BufferBuilder(INITIAL_BUFFER_CAPACITY));
            }
        }

        BufferBuilder builder(RenderType layer) {
            return builders.get(layer);
        }

        void discardAll() {
            for (BufferBuilder builder : builders.values()) {
                if (builder.building()) {
                    builder.endOrDiscardIfEmpty();
                }
                builder.discard();
            }
        }
    }

    static final class BakedResult {

        private final Map<RenderType, BufferBuilder.RenderedBuffer> layers;

        @Nullable
        private final BufferBuilder.SortState translucentSortState;

        private final int translucentQuadCount;
        private final TextureAtlasSprite[] animatedSprites;
        private boolean consumed;

        BakedResult(
                Map<RenderType, BufferBuilder.RenderedBuffer> layers,
                @Nullable BufferBuilder.SortState translucentSortState,
                int translucentQuadCount,
                TextureAtlasSprite[] animatedSprites) {
            this.layers = layers;
            this.translucentSortState = translucentSortState;
            this.translucentQuadCount = translucentQuadCount;
            this.animatedSprites = animatedSprites;
        }

        SceneMesh upload() {
            consumed = true;
            Map<RenderType, VertexBuffer> uploaded = new Reference2ObjectLinkedOpenHashMap<>();
            for (Map.Entry<RenderType, BufferBuilder.RenderedBuffer> entry : layers.entrySet()) {
                BufferBuilder.RenderedBuffer rendered = entry.getValue();
                VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
                vbo.bind();
                vbo.upload(rendered);
                VertexBuffer.unbind();
                uploaded.put(entry.getKey(), vbo);
            }
            layers.clear();
            return new SceneMesh(uploaded, translucentSortState, translucentQuadCount, animatedSprites);
        }

        void discard() {
            if (consumed) {
                return;
            }
            consumed = true;
            for (BufferBuilder.RenderedBuffer rendered : layers.values()) {
                rendered.release();
            }
            layers.clear();
        }
    }

    private SceneMeshBaker() {}

    @Nullable
    static BakedResult bake(SceneBlockAccess access, BufferPack pack, BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean()) {
            return null;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = minecraft.getBlockRenderer();
        ModelBlockRenderer modelRenderer = dispatcher.getModelRenderer();
        Function<ResourceLocation, TextureAtlasSprite> blockAtlas =
                minecraft.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);

        Set<RenderType> startedLayers =
                new ReferenceOpenHashSet<>(RenderType.chunkBufferLayers().size());
        Set<TextureAtlasSprite> animatedSprites = new LinkedHashSet<>();
        Reference2BooleanOpenHashMap<BlockState> opaqueCache = new Reference2BooleanOpenHashMap<>();
        Reference2BooleanOpenHashMap<BlockState> unalignedQuadsCache = new Reference2BooleanOpenHashMap<>();
        opaqueCache.defaultReturnValue(false);
        unalignedQuadsCache.defaultReturnValue(false);

        PoseStack poseStack = new PoseStack();
        RandomSource random = new SingleThreadedRandomSource(0L);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos neighborCursor = new BlockPos.MutableBlockPos();
        FaceFilteredModel filteredModel = new FaceFilteredModel();
        SceneLiquidVertexConsumer liquidConsumer = new SceneLiquidVertexConsumer();
        boolean checkFluids = access.hasFluidBlocks();
        boolean checkBlockEntities = access.hasBlockEntities();
        int[] visited = {0};

        ModelBlockRenderer.enableCaching();
        try {
            access.forEachVisibleBlock((x, y, z, state) -> {
                if ((++visited[0] & CANCEL_CHECK_MASK) == 0 && cancelled.getAsBoolean()) {
                    return false;
                }
                if (state.isAir()) {
                    return true;
                }
                FluidState fluidState = checkFluids ? state.getFluidState() : null;
                boolean hasFluid = fluidState != null && !fluidState.isEmpty();
                boolean hasModel = state.getRenderShape() == RenderShape.MODEL;
                if (!hasFluid && !hasModel) {
                    return true;
                }

                cursor.set(x, y, z);
                if (isFullyOccluded(x, y, z, access, neighborCursor, opaqueCache)) {
                    return true;
                }

                if (hasFluid) {
                    RenderType fluidLayer = ItemBlockRenderTypes.getRenderLayer(fluidState);
                    BufferBuilder fluidBuilder = beginLayer(pack, startedLayers, fluidLayer);
                    if (fluidBuilder != null) {
                        liquidConsumer.reset(
                                fluidBuilder,
                                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(x)),
                                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(y)),
                                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(z)));
                        dispatcher.renderLiquid(cursor, access, liquidConsumer, state, fluidState);
                        collectFluidSprites(blockAtlas, fluidState, animatedSprites);
                    }
                }

                if (!hasModel) {
                    return true;
                }

                int visibleFaceMask = 0;
                for (int i = 0; i < DIRECTIONS.length; i++) {
                    Direction dir = DIRECTIONS[i];
                    neighborCursor.set(x + dir.getStepX(), y + dir.getStepY(), z + dir.getStepZ());
                    if (Block.shouldRenderFace(state, access, cursor, dir, neighborCursor)) {
                        visibleFaceMask |= 1 << i;
                    }
                }

                BakedModel model = dispatcher.getBlockModel(state);
                if (visibleFaceMask == 0 && !hasUnalignedQuads(model, state, random, unalignedQuadsCache)) {
                    return true;
                }

                ModelData modelData = ModelData.EMPTY;
                if (checkBlockEntities && state.hasBlockEntity()) {
                    modelData = access.blockEntityModelData(x, y, z);
                    if (modelData == ModelData.EMPTY) {
                        BlockEntity blockEntity = access.getBlockEntity(cursor);
                        if (blockEntity != null) {
                            modelData = blockEntity.getModelData();
                        }
                    }
                }
                modelData = model.getModelData(access, cursor, state, modelData);

                long seed = state.getSeed(cursor);
                random.setSeed(seed);
                ChunkRenderTypeSet renderTypes = model.getRenderTypes(state, random, modelData);
                filteredModel.reset(model, visibleFaceMask);

                poseStack.pushPose();
                poseStack.translate(x, y, z);
                for (RenderType layer : renderTypes) {
                    BufferBuilder builder = beginLayer(pack, startedLayers, layer);
                    if (builder == null) {
                        continue;
                    }
                    modelRenderer.tesselateBlock(
                            access,
                            filteredModel,
                            state,
                            cursor,
                            poseStack,
                            builder,
                            false,
                            random,
                            seed,
                            OverlayTexture.NO_OVERLAY,
                            modelData,
                            layer);
                }
                poseStack.popPose();
                return true;
            });

            if (cancelled.getAsBoolean()) {
                pack.discardAll();
                return null;
            }

            BufferBuilder.SortState translucentSortState = null;
            int translucentQuadCount = 0;
            RenderType translucent = RenderType.translucent();
            if (startedLayers.contains(translucent)) {
                BufferBuilder translucentBuilder = pack.builder(translucent);
                if (!translucentBuilder.isCurrentBatchEmpty()) {
                    translucentBuilder.setQuadSorting(com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
                    translucentSortState = translucentBuilder.getSortState();
                }
            }

            Map<RenderType, BufferBuilder.RenderedBuffer> renderedLayers =
                    new Reference2ObjectArrayMap<>(startedLayers.size());
            for (RenderType layer : startedLayers) {
                BufferBuilder.RenderedBuffer rendered = pack.builder(layer).endOrDiscardIfEmpty();
                if (rendered != null) {
                    if (layer == translucent) {
                        translucentQuadCount = rendered.drawState().vertexCount() / 4;
                    }
                    renderedLayers.put(layer, rendered);
                }
            }
            if (cancelled.getAsBoolean()) {
                for (BufferBuilder.RenderedBuffer rendered : renderedLayers.values()) {
                    rendered.release();
                }
                return null;
            }
            return new BakedResult(
                    renderedLayers,
                    translucentSortState,
                    translucentQuadCount,
                    animatedSprites.toArray(TextureAtlasSprite[]::new));
        } catch (Throwable throwable) {
            pack.discardAll();
            throw throwable;
        } finally {
            ModelBlockRenderer.clearCache();
        }
    }

    @Nullable
    private static BufferBuilder beginLayer(BufferPack pack, Set<RenderType> startedLayers, RenderType layer) {
        BufferBuilder builder = pack.builder(layer);
        if (builder == null) {
            return null;
        }
        if (startedLayers.add(layer)) {
            builder.begin(layer.mode(), layer.format());
        }
        return builder;
    }

    private static boolean isOpaqueFullCube(
            BlockState state, SceneBlockAccess access, BlockPos pos, Reference2BooleanOpenHashMap<BlockState> cache) {
        if (cache.containsKey(state)) {
            return cache.getBoolean(state);
        }
        boolean opaque = state.canOcclude() && state.isSolidRender(access, pos);
        cache.put(state, opaque);
        return opaque;
    }

    private static boolean isFullyOccluded(
            int x,
            int y,
            int z,
            SceneBlockAccess access,
            BlockPos.MutableBlockPos cursor,
            Reference2BooleanOpenHashMap<BlockState> opaqueCache) {
        for (Direction dir : DIRECTIONS) {
            int nx = x + dir.getStepX();
            int ny = y + dir.getStepY();
            int nz = z + dir.getStepZ();
            BlockState neighbor = access.getBlockState(nx, ny, nz);
            if (!neighbor.canOcclude()) {
                return false;
            }
            cursor.set(nx, ny, nz);
            if (!isOpaqueFullCube(neighbor, access, cursor, opaqueCache)) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasUnalignedQuads(
            BakedModel model, BlockState state, RandomSource random, Reference2BooleanOpenHashMap<BlockState> cache) {
        if (cache.containsKey(state)) {
            return cache.getBoolean(state);
        }
        BakedModel base = model;
        while (base instanceof CTMBakedModel ctm) {
            base = ctm.wrappedModel();
        }
        boolean hasUnaligned;
        if (base instanceof SimpleBakedModel
                || base instanceof MultiPartBakedModel
                || base instanceof WeightedBakedModel) {
            random.setSeed(42L);
            List<?> quads = base.getQuads(state, null, random, ModelData.EMPTY, null);
            hasUnaligned = !quads.isEmpty();
        } else {
            hasUnaligned = true;
        }
        cache.put(state, hasUnaligned);
        return hasUnaligned;
    }

    private static void collectFluidSprites(
            Function<ResourceLocation, TextureAtlasSprite> atlas,
            FluidState fluidState,
            Set<TextureAtlasSprite> sprites) {
        IClientFluidTypeExtensions props = IClientFluidTypeExtensions.of(fluidState);
        if (props.getStillTexture() != null) {
            sprites.add(atlas.apply(props.getStillTexture()));
        }
        if (props.getFlowingTexture() != null) {
            sprites.add(atlas.apply(props.getFlowingTexture()));
        }
    }
}
