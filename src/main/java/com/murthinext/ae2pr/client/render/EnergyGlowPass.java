package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

/** 将主世界中的能量半透明几何延迟到半透明地形与粒子之后统一绘制，避免被后方水体等半透明方块覆盖。 */
@OnlyIn(Dist.CLIENT)
final class EnergyGlowPass {

    private static final Long2ObjectLinkedOpenHashMap<Entry> PENDING = new Long2ObjectLinkedOpenHashMap<>();
    private static final List<Entry> SORTED = new ArrayList<>();

    @Nullable
    private static MultiBufferSource.BufferSource sharedBuffers;

    private static boolean inWorldBlockEntityPass;

    private EnergyGlowPass() {}

    static boolean shouldDefer(@Nullable Level level) {
        return inWorldBlockEntityPass && level != null && level == Minecraft.getInstance().level;
    }

    static void enqueue(BlockPos controllerPos, BlockPos coreCenter, EnergyGeometryRenderer.GlowEmitter emitter) {
        PENDING.put(
                controllerPos.asLong(),
                new Entry(coreCenter.getX() + 0.5, coreCenter.getY() + 0.5, coreCenter.getZ() + 0.5, emitter));
    }

    static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            PENDING.clear();
            inWorldBlockEntityPass = true;
            return;
        }
        if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            inWorldBlockEntityPass = false;
            return;
        }
        if (stage != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        inWorldBlockEntityPass = false;
        if (PENDING.isEmpty()) {
            return;
        }
        flush(event.getPoseStack(), event.getCamera().getPosition());
    }

    static void clear() {
        inWorldBlockEntityPass = false;
        PENDING.clear();
        SORTED.clear();
    }

    private static void flush(PoseStack poseStack, Vec3 cameraPos) {
        SORTED.clear();
        SORTED.addAll(PENDING.values());
        PENDING.clear();
        if (SORTED.size() > 1) {
            SORTED.sort((a, b) -> Double.compare(b.distanceSqTo(cameraPos), a.distanceSqTo(cameraPos)));
        }

        boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        float[] prevColor = RenderSystem.getShaderColor().clone();
        try {
            RenderSystem.enableCull();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            MultiBufferSource.BufferSource buffers = buffers();
            VertexConsumer consumer = buffers.getBuffer(EnergyGeometryRenderer.energyGlow());
            for (Entry entry : SORTED) {
                emitEntry(poseStack, consumer, cameraPos, entry);
            }
            buffers.endBatch(EnergyGeometryRenderer.energyGlow());

            // 极佳画质下粒子目标依赖深度参与合成，着色后补写深度以与水体按真实前后关系排序
            if (Minecraft.useShaderTransparency()) {
                VertexConsumer depth = buffers.getBuffer(EnergyGeometryRenderer.energyGlowDepth());
                for (Entry entry : SORTED) {
                    emitEntry(poseStack, depth, cameraPos, entry);
                }
                buffers.endBatch(EnergyGeometryRenderer.energyGlowDepth());
            }
        } finally {
            RenderSystem.setShaderColor(prevColor[0], prevColor[1], prevColor[2], prevColor[3]);
            if (prevDepthTest) {
                RenderSystem.enableDepthTest();
            } else {
                RenderSystem.disableDepthTest();
            }
            if (prevCull) {
                RenderSystem.enableCull();
            } else {
                RenderSystem.disableCull();
            }
            SORTED.clear();
        }
    }

    private static void emitEntry(PoseStack poseStack, VertexConsumer consumer, Vec3 cameraPos, Entry entry) {
        poseStack.pushPose();
        poseStack.translate(entry.coreX - cameraPos.x, entry.coreY - cameraPos.y, entry.coreZ - cameraPos.z);
        entry.emitter.emit(poseStack, consumer);
        poseStack.popPose();
    }

    private static MultiBufferSource.BufferSource buffers() {
        RenderSystem.assertOnRenderThread();
        if (sharedBuffers == null) {
            sharedBuffers = MultiBufferSource.immediate(new BufferBuilder(4096));
        }
        return sharedBuffers;
    }

    private record Entry(double coreX, double coreY, double coreZ, EnergyGeometryRenderer.GlowEmitter emitter) {

        double distanceSqTo(Vec3 pos) {
            double dx = coreX - pos.x;
            double dy = coreY - pos.y;
            double dz = coreZ - pos.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
