package com.murthinext.ae2pr.integration.guideme;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.client.render.scene.SceneBlockAccess;
import com.murthinext.ae2pr.client.render.scene.SceneMeshController;
import com.murthinext.ae2pr.core.config.ServerConfig;
import guideme.scene.CameraSettings;
import guideme.scene.GuidebookScene;
import guideme.scene.SodiumCompat;
import guideme.scene.annotation.InWorldAnnotation;
import guideme.scene.level.GuidebookLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

// GuideME 场景优化桥接：为 GuidebookLevel 接入共用 VBO 缓存、包围盒与投影缓存
@OnlyIn(Dist.CLIENT)
public final class GuidebookSceneBridge {

    private static final int ASYNC_SNAPSHOT_THRESHOLD = 2048;
    private static final int MAX_DENSE_VOLUME = 4_194_304;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Map<GuidebookLevel, SceneMeshController> CONTROLLERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    @FunctionalInterface
    public interface BlockEntityRendererCallback {
        void render(PoseStack stack, BlockEntity blockEntity, MultiBufferSource buffers, float partialTick);
    }

    @FunctionalInterface
    public interface EntitiesRendererCallback {
        void render(GuidebookLevel level, MultiBufferSource.BufferSource buffers, float partialTick);
    }

    public interface OptimizedLevel extends SceneBlockAccess {

        long ae2pr$geometryRevision();

        int ae2pr$filledBlockCount();

        Collection<BlockEntity> ae2pr$cachedBlockEntities();

        SceneBlockAccess ae2pr$createRenderSnapshot(boolean copyForAsync);

        void ae2pr$forEachFilledBlock(BlockPosVisitor visitor);
    }

    @FunctionalInterface
    public interface BlockPosVisitor {
        void visit(int x, int y, int z, BlockState state);
    }

    private GuidebookSceneBridge() {}

    public static void clear() {
        synchronized (CONTROLLERS) {
            for (SceneMeshController controller : CONTROLLERS.values()) {
                controller.close();
            }
            CONTROLLERS.clear();
        }
    }

    public static boolean renderContent(
            GuidebookLevel level,
            MultiBufferSource.BufferSource buffers,
            BlockEntityRendererCallback blockEntityCallback,
            EntitiesRendererCallback entitiesCallback) {
        if (!ServerConfig.ENABLE_ACCELERATED_GUIDEME.get()) {
            if (!CONTROLLERS.isEmpty()) {
                clear();
            }
            return false;
        }
        // 站点导出器等自定义 BufferSource 子类保持走 GuideME 原生路径
        if (buffers.getClass() != MultiBufferSource.BufferSource.class
                || !(level instanceof OptimizedLevel optimized)) {
            return false;
        }
        SceneMeshController controller;
        synchronized (CONTROLLERS) {
            controller = CONTROLLERS.computeIfAbsent(level, ignored -> new SceneMeshController());
        }
        int blockCount = optimized.ae2pr$filledBlockCount();
        boolean copyForAsync = blockCount > ASYNC_SNAPSHOT_THRESHOLD;
        boolean meshReady = controller.ensureMesh(
                optimized.ae2pr$geometryRevision(),
                blockCount,
                () -> optimized.ae2pr$createRenderSnapshot(copyForAsync));

        Matrix4f modelView = RenderSystem.getModelViewMatrix();
        Matrix4f projection = RenderSystem.getProjectionMatrix();

        RenderSystem.runAsFancy(() -> {
            if (meshReady) {
                controller.drawOpaque(modelView, projection);
                controller.forEachAnimatedSprite(SodiumCompat::markSpriteActive);
            }

            Collection<BlockEntity> blockEntities = optimized.ae2pr$cachedBlockEntities();
            if (!blockEntities.isEmpty()) {
                PoseStack poseStack = new PoseStack();
                float partialTick = level.getPartialTick();
                for (BlockEntity blockEntity : blockEntities) {
                    blockEntityCallback.render(poseStack, blockEntity, buffers, partialTick);
                }
            }

            entitiesCallback.render(level, buffers, level.getPartialTick());

            buffers.endBatch(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
            buffers.endBatch(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
            buffers.endBatch(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
            buffers.endBatch(RenderType.entitySmoothCutout(TextureAtlas.LOCATION_BLOCKS));
            buffers.endBatch(RenderType.solid());
            buffers.endBatch(RenderType.endPortal());
            buffers.endBatch(RenderType.endGateway());
            buffers.endBatch(Sheets.solidBlockSheet());
            buffers.endBatch(Sheets.cutoutBlockSheet());
            buffers.endBatch(Sheets.bedSheet());
            buffers.endBatch(Sheets.shulkerBoxSheet());
            buffers.endBatch(Sheets.signSheet());
            buffers.endBatch(Sheets.hangingSignSheet());
            buffers.endBatch(Sheets.chestSheet());
            buffers.endLastBatch();

            if (meshReady) {
                controller.drawTranslucent(modelView, projection);
            }
        });
        return true;
    }

    public static Vector4f computeScreenBounds(GuidebookScene scene) {
        CameraSettings cameraSettings = scene.getCameraSettings();
        float oldOffsetX = cameraSettings.getOffsetX();
        float oldOffsetY = cameraSettings.getOffsetY();
        cameraSettings.setOffsetX(0.0F);
        cameraSettings.setOffsetY(0.0F);
        Matrix4f viewMatrix = cameraSettings.getViewMatrix();
        cameraSettings.setOffsetX(oldOffsetX);
        cameraSettings.setOffsetY(oldOffsetY);

        GuidebookLevel level = scene.getLevel();
        float m00 = viewMatrix.m00();
        float m10 = viewMatrix.m10();
        float m20 = viewMatrix.m20();
        float m30 = viewMatrix.m30();
        float m01 = viewMatrix.m01();
        float m11 = viewMatrix.m11();
        float m21 = viewMatrix.m21();
        float m31 = viewMatrix.m31();

        float halfExtentX = 0.5F * (Math.abs(m00) + Math.abs(m10) + Math.abs(m20));
        float halfExtentY = 0.5F * (Math.abs(m01) + Math.abs(m11) + Math.abs(m21));
        float centerOffsetX = 0.5F * (m00 + m10 + m20) + m30;
        float centerOffsetY = 0.5F * (m01 + m11 + m21) + m31;

        float[] blockBounds = {
            Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
        };
        if (level instanceof OptimizedLevel optimized) {
            optimized.ae2pr$forEachFilledBlock((x, y, z, state) -> {
                if (!state.hasBlockEntity() && state.getRenderShape() == RenderShape.INVISIBLE) {
                    return;
                }
                float px = m00 * x + m10 * y + m20 * z;
                float py = m01 * x + m11 * y + m21 * z;
                if (px < blockBounds[0]) {
                    blockBounds[0] = px;
                }
                if (py < blockBounds[1]) {
                    blockBounds[1] = py;
                }
                if (px > blockBounds[2]) {
                    blockBounds[2] = px;
                }
                if (py > blockBounds[3]) {
                    blockBounds[3] = py;
                }
            });
        }

        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        if (Float.isFinite(blockBounds[0])) {
            minX = blockBounds[0] + centerOffsetX - halfExtentX;
            minY = blockBounds[1] + centerOffsetY - halfExtentY;
            maxX = blockBounds[2] + centerOffsetX + halfExtentX;
            maxY = blockBounds[3] + centerOffsetY + halfExtentY;
        }

        Vector3f tmpPos = new Vector3f();
        for (Entity entity : level.getEntitiesForRendering()) {
            AABB entityBounds = entity.getBoundingBox();
            for (int xc = 0; xc <= 1; xc++) {
                for (int yc = 0; yc <= 1; yc++) {
                    for (int zc = 0; zc <= 1; zc++) {
                        viewMatrix.transformPosition(
                                (float) (xc == 0 ? entityBounds.minX : entityBounds.maxX),
                                (float) (yc == 0 ? entityBounds.minY : entityBounds.maxY),
                                (float) (zc == 0 ? entityBounds.minZ : entityBounds.maxZ),
                                tmpPos);
                        if (tmpPos.x < minX) {
                            minX = tmpPos.x;
                        }
                        if (tmpPos.y < minY) {
                            minY = tmpPos.y;
                        }
                        if (tmpPos.x > maxX) {
                            maxX = tmpPos.x;
                        }
                        if (tmpPos.y > maxY) {
                            maxY = tmpPos.y;
                        }
                    }
                }
            }
        }

        if (!Float.isFinite(minX) || !Float.isFinite(maxX)) {
            minX = 0.0F;
            minY = 0.0F;
            maxX = 0.0F;
            maxY = 0.0F;
        }

        for (InWorldAnnotation highlight : scene.getInWorldAnnotations()) {
            Pair<Vector2f, Vector2f> bounds = highlight.getScreenBounds(viewMatrix);
            minX = Math.min(minX, bounds.getLeft().x);
            minY = Math.min(minY, bounds.getLeft().y);
            maxX = Math.max(maxX, bounds.getRight().x);
            maxY = Math.max(maxY, bounds.getRight().y);
        }

        return new Vector4f(minX, minY, maxX, maxY);
    }

    public static SceneBlockAccess createAsyncSnapshot(GuidebookLevel level, LongSet filledBlocks, Biome plainsBiome) {
        int count = filledBlocks.size();
        int[] xs = new int[count];
        int[] ys = new int[count];
        int[] zs = new int[count];
        BlockState[] states = new BlockState[count];
        Long2ObjectOpenHashMap<ModelData> blockEntityModelData = null;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        boolean hasFluids = false;
        int actual = 0;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        LongIterator it = filledBlocks.iterator();
        while (it.hasNext()) {
            long packed = it.nextLong();
            int x = BlockPos.getX(packed);
            int y = BlockPos.getY(packed);
            int z = BlockPos.getZ(packed);
            cursor.set(x, y, z);
            BlockState state = level.getBlockState(cursor);
            if (state.isAir()) {
                continue;
            }
            xs[actual] = x;
            ys[actual] = y;
            zs[actual] = z;
            states[actual] = state;
            actual++;
            if (!hasFluids && !state.getFluidState().isEmpty()) {
                hasFluids = true;
            }
            if (state.hasBlockEntity()) {
                BlockEntity blockEntity = level.getBlockEntity(cursor);
                if (blockEntity != null) {
                    ModelData data = blockEntity.getModelData();
                    if (data != ModelData.EMPTY) {
                        if (blockEntityModelData == null) {
                            blockEntityModelData = new Long2ObjectOpenHashMap<>();
                        }
                        blockEntityModelData.put(packed, data);
                    }
                }
            }
            if (x < minX) {
                minX = x;
            }
            if (y < minY) {
                minY = y;
            }
            if (z < minZ) {
                minZ = z;
            }
            if (x > maxX) {
                maxX = x;
            }
            if (y > maxY) {
                maxY = y;
            }
            if (z > maxZ) {
                maxZ = z;
            }
        }
        if (actual == 0) {
            return new SparseSnapshot(
                    new Long2ObjectOpenHashMap<>(0),
                    null,
                    new int[0],
                    new int[0],
                    new int[0],
                    0,
                    0,
                    1,
                    false,
                    plainsBiome,
                    level.getLightEngine());
        }

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;
        long volume = (long) sizeX * (long) sizeY * (long) sizeZ;
        if (volume > 0 && volume <= MAX_DENSE_VOLUME && volume <= Math.max(262_144L, (long) actual * 8L)) {
            int strideZ = sizeX;
            int strideY = sizeX * sizeZ;
            BlockState[] grid = new BlockState[(int) volume];
            for (int i = 0; i < actual; i++) {
                grid[(ys[i] - minY) * strideY + (zs[i] - minZ) * strideZ + (xs[i] - minX)] = states[i];
            }
            return new DenseSnapshot(
                    grid,
                    blockEntityModelData,
                    xs,
                    ys,
                    zs,
                    actual,
                    minX,
                    minY,
                    minZ,
                    sizeX,
                    sizeY,
                    sizeZ,
                    strideY,
                    strideZ,
                    hasFluids,
                    plainsBiome,
                    level.getLightEngine());
        }

        Long2ObjectOpenHashMap<BlockState> sparse = new Long2ObjectOpenHashMap<>(actual);
        for (int i = 0; i < actual; i++) {
            sparse.put(BlockPos.asLong(xs[i], ys[i], zs[i]), states[i]);
        }
        return new SparseSnapshot(
                sparse,
                blockEntityModelData,
                xs,
                ys,
                zs,
                actual,
                minY,
                sizeY,
                hasFluids,
                plainsBiome,
                level.getLightEngine());
    }

    private static float shadeFor(Direction direction, boolean shade) {
        if (!shade) {
            return 1.0F;
        }
        return switch (direction) {
            case DOWN -> 0.5F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
            default -> 1.0F;
        };
    }

    private static final class DenseSnapshot implements SceneBlockAccess {

        private final BlockState[] grid;

        @Nullable
        private final Long2ObjectOpenHashMap<ModelData> blockEntityModelData;

        private final int[] xs;
        private final int[] ys;
        private final int[] zs;
        private final int count;
        private final int minX;
        private final int minY;
        private final int minZ;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final int strideY;
        private final int strideZ;
        private final boolean hasFluids;
        private final Biome plainsBiome;
        private final LevelLightEngine lightEngine;

        private DenseSnapshot(
                BlockState[] grid,
                @Nullable Long2ObjectOpenHashMap<ModelData> blockEntityModelData,
                int[] xs,
                int[] ys,
                int[] zs,
                int count,
                int minX,
                int minY,
                int minZ,
                int sizeX,
                int sizeY,
                int sizeZ,
                int strideY,
                int strideZ,
                boolean hasFluids,
                Biome plainsBiome,
                LevelLightEngine lightEngine) {
            this.grid = grid;
            this.blockEntityModelData = blockEntityModelData;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            this.count = count;
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            this.strideY = strideY;
            this.strideZ = strideZ;
            this.hasFluids = hasFluids;
            this.plainsBiome = plainsBiome;
            this.lightEngine = lightEngine;
        }

        @Override
        public int visibleBlockCount() {
            return count;
        }

        @Override
        public void forEachVisibleBlock(BlockVisitor visitor) {
            for (int i = 0; i < count; i++) {
                int x = xs[i];
                int y = ys[i];
                int z = zs[i];
                BlockState state = grid[(y - minY) * strideY + (z - minZ) * strideZ + (x - minX)];
                if (state != null && !visitor.visit(x, y, z, state)) {
                    return;
                }
            }
        }

        @Override
        public BlockState getBlockState(int x, int y, int z) {
            int lx = x - minX;
            int ly = y - minY;
            int lz = z - minZ;
            if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= sizeY || lz >= sizeZ) {
                return AIR;
            }
            BlockState state = grid[ly * strideY + lz * strideZ + lx];
            return state == null ? AIR : state;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return getBlockState(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return sizeY;
        }

        @Override
        public int getMinBuildHeight() {
            return minY;
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return shadeFor(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return lightEngine;
        }

        @Override
        public int getBrightness(LightLayer lightLayer, BlockPos pos) {
            return 15;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int skyDarken) {
            return 15;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return resolver.getColor(plainsBiome, pos.getX(), pos.getZ());
        }

        @Override
        public boolean hasFluidBlocks() {
            return hasFluids;
        }

        @Override
        public boolean hasBlockEntities() {
            return blockEntityModelData != null;
        }

        @Override
        public ModelData blockEntityModelData(int x, int y, int z) {
            if (blockEntityModelData == null) {
                return ModelData.EMPTY;
            }
            ModelData data = blockEntityModelData.get(BlockPos.asLong(x, y, z));
            return data == null ? ModelData.EMPTY : data;
        }
    }

    private static final class SparseSnapshot implements SceneBlockAccess {

        private final Long2ObjectOpenHashMap<BlockState> states;

        @Nullable
        private final Long2ObjectOpenHashMap<ModelData> blockEntityModelData;

        private final int[] xs;
        private final int[] ys;
        private final int[] zs;
        private final int count;
        private final int minY;
        private final int sizeY;
        private final boolean hasFluids;
        private final Biome plainsBiome;
        private final LevelLightEngine lightEngine;

        private SparseSnapshot(
                Long2ObjectOpenHashMap<BlockState> states,
                @Nullable Long2ObjectOpenHashMap<ModelData> blockEntityModelData,
                int[] xs,
                int[] ys,
                int[] zs,
                int count,
                int minY,
                int sizeY,
                boolean hasFluids,
                Biome plainsBiome,
                LevelLightEngine lightEngine) {
            this.states = states;
            this.blockEntityModelData = blockEntityModelData;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            this.count = count;
            this.minY = minY;
            this.sizeY = sizeY;
            this.hasFluids = hasFluids;
            this.plainsBiome = plainsBiome;
            this.lightEngine = lightEngine;
        }

        @Override
        public int visibleBlockCount() {
            return count;
        }

        @Override
        public void forEachVisibleBlock(BlockVisitor visitor) {
            for (int i = 0; i < count; i++) {
                int x = xs[i];
                int y = ys[i];
                int z = zs[i];
                BlockState state = states.get(BlockPos.asLong(x, y, z));
                if (state != null && !visitor.visit(x, y, z, state)) {
                    return;
                }
            }
        }

        @Override
        public BlockState getBlockState(int x, int y, int z) {
            BlockState state = states.get(BlockPos.asLong(x, y, z));
            return state == null ? AIR : state;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return getBlockState(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return sizeY;
        }

        @Override
        public int getMinBuildHeight() {
            return minY;
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return shadeFor(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return lightEngine;
        }

        @Override
        public int getBrightness(LightLayer lightLayer, BlockPos pos) {
            return 15;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int skyDarken) {
            return 15;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return resolver.getColor(plainsBiome, pos.getX(), pos.getZ());
        }

        @Override
        public boolean hasFluidBlocks() {
            return hasFluids;
        }

        @Override
        public boolean hasBlockEntities() {
            return blockEntityModelData != null;
        }

        @Override
        public ModelData blockEntityModelData(int x, int y, int z) {
            if (blockEntityModelData == null) {
                return ModelData.EMPTY;
            }
            ModelData data = blockEntityModelData.get(BlockPos.asLong(x, y, z));
            return data == null ? ModelData.EMPTY : data;
        }
    }
}
