package com.murthinext.ae2pr.mixin.guideme;

import com.murthinext.ae2pr.client.render.scene.SceneBlockAccess;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.integration.guideme.GuidebookSceneBridge;
import guideme.scene.level.GuidebookLevel;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 为 GuideME 的 {@link GuidebookLevel} 补充几何版本号、包围盒缓存、方块实体索引与光照跳过，并实现 {@link GuidebookSceneBridge.OptimizedLevel} 供 VBO 烘焙复用。
 *
 * <ul>
 *     <li>{@code addFilledBlock} / {@code removeFilledBlock}（TAIL）：递增几何版本号并失效包围盒与方块实体缓存。</li>
 *     <li>{@code addEntity} / {@code removeEntity}（TAIL）：失效包围盒缓存。</li>
 *     <li>{@code sendBlockUpdated}（TAIL）：递增几何版本号并失效方块实体缓存。</li>
 *     <li>{@code prepareLighting}（HEAD）：跳过位于已点亮区块内部方块的重复光照初始化。</li>
 *     <li>{@code getBounds}（HEAD / RETURN）：复用已缓存包围盒，未命中时回写缓存。</li>
 * </ul>
 */
@Pseudo
@Mixin(value = GuidebookLevel.class, remap = false)
public abstract class GuidebookLevelMixin implements GuidebookSceneBridge.OptimizedLevel {

    @Shadow(remap = false)
    @Final
    private LongSet filledBlocks;

    @Shadow(remap = false)
    @Final
    private LongSet litSections;

    @Shadow(remap = false)
    @Final
    private Holder<Biome> biome;

    @Unique
    private long ae2pr$revision;

    @Unique
    private long ae2pr$lastLitChunk = Long.MIN_VALUE;

    @Unique
    @Nullable
    private GuidebookLevel.Bounds ae2pr$cachedBounds;

    @Unique
    private boolean ae2pr$boundsDirty = true;

    @Unique
    private List<BlockEntity> ae2pr$cachedBlockEntities = List.of();

    @Unique
    private boolean ae2pr$blockEntitiesDirty = true;

    @Unique
    private boolean ae2pr$hasFluids;

    @Unique
    private final BlockPos.MutableBlockPos ae2pr$lookupPos = new BlockPos.MutableBlockPos();

    @Inject(method = "addFilledBlock", at = @At("TAIL"), remap = false)
    private void ae2pr$onAddFilledBlock(BlockPos pos, CallbackInfo ci) {
        ae2pr$revision++;
        ae2pr$boundsDirty = true;
        ae2pr$blockEntitiesDirty = true;
    }

    @Inject(method = "removeFilledBlock", at = @At("TAIL"), remap = false)
    private void ae2pr$onRemoveFilledBlock(BlockPos pos, CallbackInfo ci) {
        ae2pr$revision++;
        ae2pr$boundsDirty = true;
        ae2pr$blockEntitiesDirty = true;
    }

    @Inject(method = "addEntity", at = @At("TAIL"), remap = false)
    private void ae2pr$onAddEntity(Entity entity, CallbackInfo ci) {
        ae2pr$boundsDirty = true;
    }

    @Inject(method = "removeEntity", at = @At("TAIL"), remap = false)
    private void ae2pr$onRemoveEntity(int entityId, Entity.RemovalReason reason, CallbackInfo ci) {
        ae2pr$boundsDirty = true;
    }

    @Inject(method = "sendBlockUpdated", at = @At("TAIL"), remap = true)
    private void ae2pr$onSendBlockUpdated(
            BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        ae2pr$revision++;
        ae2pr$blockEntitiesDirty = true;
    }

    // 非区块边界方块直接跳过已点亮区块的重复光照检查
    @Inject(method = "prepareLighting", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$skipPreparedLighting(BlockPos pos, CallbackInfo ci) {
        if (!ServerConfig.ENABLE_ACCELERATED_GUIDEME.get()) {
            return;
        }
        int localX = pos.getX() & 15;
        int localZ = pos.getZ() & 15;
        if (localX > 0 && localX < 15 && localZ > 0 && localZ < 15) {
            long chunkKey = ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunkKey == ae2pr$lastLitChunk || litSections.contains(chunkKey)) {
                ae2pr$lastLitChunk = chunkKey;
                ci.cancel();
            }
        }
    }

    @Inject(method = "getBounds", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$returnCachedBounds(CallbackInfoReturnable<GuidebookLevel.Bounds> cir) {
        if (!ServerConfig.ENABLE_ACCELERATED_GUIDEME.get()) {
            return;
        }
        if (!ae2pr$boundsDirty && ae2pr$cachedBounds != null) {
            cir.setReturnValue(ae2pr$cachedBounds);
        }
    }

    @Inject(method = "getBounds", at = @At("RETURN"), remap = false)
    private void ae2pr$storeCachedBounds(CallbackInfoReturnable<GuidebookLevel.Bounds> cir) {
        ae2pr$cachedBounds = cir.getReturnValue();
        ae2pr$boundsDirty = false;
    }

    @Override
    public long ae2pr$geometryRevision() {
        return ae2pr$revision;
    }

    @Override
    public int ae2pr$filledBlockCount() {
        return filledBlocks.size();
    }

    @Override
    public Collection<BlockEntity> ae2pr$cachedBlockEntities() {
        ae2pr$refreshMetadataIfNeeded();
        return ae2pr$cachedBlockEntities;
    }

    @Override
    public SceneBlockAccess ae2pr$createRenderSnapshot(boolean copyForAsync) {
        GuidebookLevel self = (GuidebookLevel) (Object) this;
        if (!copyForAsync) {
            ae2pr$refreshMetadataIfNeeded();
            return this;
        }
        return GuidebookSceneBridge.createAsyncSnapshot(self, filledBlocks, biome.value());
    }

    @Override
    public void ae2pr$forEachFilledBlock(GuidebookSceneBridge.BlockPosVisitor visitor) {
        GuidebookLevel self = (GuidebookLevel) (Object) this;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        LongIterator it = filledBlocks.iterator();
        while (it.hasNext()) {
            long packed = it.nextLong();
            int x = BlockPos.getX(packed);
            int y = BlockPos.getY(packed);
            int z = BlockPos.getZ(packed);
            cursor.set(x, y, z);
            visitor.visit(x, y, z, self.getBlockState(cursor));
        }
    }

    @Override
    public int visibleBlockCount() {
        return filledBlocks.size();
    }

    @Override
    public void forEachVisibleBlock(BlockVisitor visitor) {
        GuidebookLevel self = (GuidebookLevel) (Object) this;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        LongIterator it = filledBlocks.iterator();
        while (it.hasNext()) {
            long packed = it.nextLong();
            int x = BlockPos.getX(packed);
            int y = BlockPos.getY(packed);
            int z = BlockPos.getZ(packed);
            cursor.set(x, y, z);
            if (!visitor.visit(x, y, z, self.getBlockState(cursor))) {
                return;
            }
        }
    }

    @Override
    public BlockState getBlockState(int x, int y, int z) {
        GuidebookLevel self = (GuidebookLevel) (Object) this;
        ae2pr$lookupPos.set(x, y, z);
        return self.getBlockState(ae2pr$lookupPos);
    }

    @Override
    public boolean hasFluidBlocks() {
        ae2pr$refreshMetadataIfNeeded();
        return ae2pr$hasFluids;
    }

    @Override
    public boolean hasBlockEntities() {
        ae2pr$refreshMetadataIfNeeded();
        return !ae2pr$cachedBlockEntities.isEmpty();
    }

    @Unique
    private void ae2pr$refreshMetadataIfNeeded() {
        if (!ae2pr$blockEntitiesDirty) {
            return;
        }
        GuidebookLevel self = (GuidebookLevel) (Object) this;
        List<BlockEntity> entities = null;
        boolean fluids = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        LongIterator it = filledBlocks.iterator();
        while (it.hasNext()) {
            cursor.set(it.nextLong());
            BlockState state = self.getBlockState(cursor);
            if (!fluids && !state.getFluidState().isEmpty()) {
                fluids = true;
            }
            if (state.hasBlockEntity()) {
                BlockEntity blockEntity = self.getBlockEntity(cursor);
                if (blockEntity != null) {
                    if (entities == null) {
                        entities = new ArrayList<>();
                    }
                    entities.add(blockEntity);
                }
            }
        }
        ae2pr$hasFluids = fluids;
        ae2pr$cachedBlockEntities = entities == null ? List.of() : List.copyOf(entities);
        ae2pr$blockEntitiesDirty = false;
    }
}
