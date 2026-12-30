package com.murthinext.ae2pr.client.render.scene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.client.scene.SceneBlockAccess;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

// 静态场景 VBO 控制器：小结构同步即刻构建，大结构后台单线程异步烘焙避免主线程卡顿
@OnlyIn(Dist.CLIENT)
public final class SceneMeshController implements AutoCloseable {

    private static final int SYNC_BLOCK_LIMIT = 2048;
    private static final AtomicInteger ASSET_GENERATION = new AtomicInteger();

    private static final ExecutorService BAKER_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ae2pr-scene-baker");
        thread.setDaemon(true);
        return thread;
    });

    private static SceneMeshBaker.BufferPack syncPack;
    private static SceneMeshBaker.BufferPack asyncPack;

    @Nullable
    private SceneMesh currentMesh;

    private boolean meshBuilt;
    private long builtRevision = Long.MIN_VALUE;
    private int builtAssetGeneration = -1;
    private long requestedRevision = Long.MIN_VALUE;
    private int requestedAssetGeneration = -1;

    @Nullable
    private BakeTask activeTask;

    public static void invalidateAll() {
        ASSET_GENERATION.incrementAndGet();
    }

    public boolean ensureMesh(long revision, int visibleBlockCount, Supplier<SceneBlockAccess> snapshotSupplier) {
        RenderSystem.assertOnRenderThread();
        int generation = ASSET_GENERATION.get();
        if (meshBuilt && builtRevision == revision && builtAssetGeneration == generation) {
            return currentMesh != null;
        }
        if (visibleBlockCount <= 0) {
            cancelActiveTask();
            replaceMesh(null, revision, generation);
            return false;
        }
        if (visibleBlockCount <= SYNC_BLOCK_LIMIT) {
            cancelActiveTask();
            SceneBlockAccess access = snapshotSupplier.get();
            SceneMeshBaker.BakedResult result = SceneMeshBaker.bake(access, syncPack(), () -> false);
            replaceMesh(result == null ? null : result.upload(), revision, generation);
            return currentMesh != null;
        }
        if (requestedRevision != revision || requestedAssetGeneration != generation) {
            cancelActiveTask();
            requestedRevision = revision;
            requestedAssetGeneration = generation;
            SceneBlockAccess snapshot = snapshotSupplier.get();
            BakeTask task = new BakeTask(snapshot, revision, generation);
            activeTask = task;
            BAKER_EXECUTOR.execute(task);
        }
        return currentMesh != null;
    }

    public void drawOpaque(Matrix4f modelView, Matrix4f projection) {
        if (currentMesh != null) {
            currentMesh.drawOpaque(modelView, projection);
        }
    }

    public void drawTranslucent(Matrix4f modelView, Matrix4f projection) {
        if (currentMesh != null) {
            currentMesh.drawTranslucent(modelView, projection);
        }
    }

    public void forEachAnimatedSprite(Consumer<TextureAtlasSprite> consumer) {
        if (currentMesh != null) {
            currentMesh.forEachAnimatedSprite(consumer);
        }
    }

    public void invalidate() {
        cancelActiveTask();
        meshBuilt = false;
        builtRevision = Long.MIN_VALUE;
        builtAssetGeneration = -1;
        requestedRevision = Long.MIN_VALUE;
        requestedAssetGeneration = -1;
    }

    @Override
    public void close() {
        invalidate();
        if (currentMesh != null) {
            currentMesh.close();
            currentMesh = null;
        }
    }

    private void cancelActiveTask() {
        if (activeTask != null) {
            activeTask.cancelled.set(true);
            activeTask = null;
        }
    }

    private void replaceMesh(@Nullable SceneMesh mesh, long revision, int generation) {
        if (currentMesh != null && currentMesh != mesh) {
            currentMesh.close();
        }
        currentMesh = mesh;
        meshBuilt = true;
        builtRevision = revision;
        builtAssetGeneration = generation;
        requestedRevision = revision;
        requestedAssetGeneration = generation;
    }

    private static SceneMeshBaker.BufferPack syncPack() {
        RenderSystem.assertOnRenderThread();
        if (syncPack == null) {
            syncPack = new SceneMeshBaker.BufferPack();
        }
        return syncPack;
    }

    private static SceneMeshBaker.BufferPack asyncPack() {
        if (asyncPack == null) {
            asyncPack = new SceneMeshBaker.BufferPack();
        }
        return asyncPack;
    }

    private final class BakeTask implements Runnable {

        private final SceneBlockAccess snapshot;
        private final long revision;
        private final int generation;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);

        private BakeTask(SceneBlockAccess snapshot, long revision, int generation) {
            this.snapshot = snapshot;
            this.revision = revision;
            this.generation = generation;
        }

        @Override
        public void run() {
            if (cancelled.get() || generation != ASSET_GENERATION.get()) {
                return;
            }
            SceneMeshBaker.BakedResult result;
            try {
                result = SceneMeshBaker.bake(
                        snapshot, asyncPack(), () -> cancelled.get() || generation != ASSET_GENERATION.get());
            } catch (Throwable throwable) {
                Log.LOGGER.error("Failed to bake static scene mesh asynchronously", throwable);
                return;
            }
            if (result == null) {
                return;
            }
            CompletableFuture<Void> uploaded = new CompletableFuture<>();
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.execute(() -> {
                try {
                    if (cancelled.get() || activeTask != this || generation != ASSET_GENERATION.get()) {
                        result.discard();
                        return;
                    }
                    activeTask = null;
                    replaceMesh(result.upload(), revision, generation);
                } catch (Throwable throwable) {
                    result.discard();
                    Log.LOGGER.error("Failed to upload static scene mesh", throwable);
                } finally {
                    uploaded.complete(null);
                }
            });
            // 等待渲染线程上传并释放共享原生缓冲，再开始下一项烘焙
            while (!uploaded.isDone()) {
                if (!minecraft.isRunning()) {
                    result.discard();
                    return;
                }
                try {
                    uploaded.get(100L, TimeUnit.MILLISECONDS);
                } catch (TimeoutException ignored) {
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    result.discard();
                    return;
                } catch (Exception ignored) {
                    return;
                }
            }
        }
    }
}
