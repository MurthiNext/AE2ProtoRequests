package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

final class IntegratedMassFabricatorDataFlow extends RenderStateShard {

    private static final RenderType DATA_SLICES = RenderType.create(
            "ae2pr_mass_fabricator_data_slices",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final float BOTTOM = 1.0F;
    private static final float TOP = IntegratedMassFabricatorStructure.PLANE_SEPARATION;
    private static final int CHAMBER_RADIUS = 2;
    private static final float MAX_SLICE_HEIGHT = 0.56F;
    private static final float MIN_SPEED = 0.04F;
    private static final float MAX_LIFETIME = (TOP - BOTTOM + MAX_SLICE_HEIGHT) / MIN_SPEED;
    private static final int SPAWN_WINDOW_TICKS = 36;
    private static final int INITIAL_SPAWN_TICKS = 8;
    private static final int SLICE_COLOR = 0xB8FFF2D1;
    private static final List<BlockPos> FLOW_COLUMNS = findFlowColumns();

    private IntegratedMassFabricatorDataFlow() {
        super("ae2pr_mass_fabricator_data_flow", () -> {}, () -> {});
    }

    private static List<BlockPos> findFlowColumns() {
        BlockPos origin = BlockPos.ZERO;
        Direction front = Direction.NORTH;
        BlockPos floor = IntegratedMassFabricatorStructure.floorCenter(origin, front, false);
        Set<BlockPos> occupied = new HashSet<>();
        for (var cell :
                IntegratedMassFabricatorStructure.PATTERN.patternCells(origin, front, Direction.UP, false, false, 0)) {
            if (cell.row() > 0 && cell.row() < IntegratedMassFabricatorStructure.PLANE_SEPARATION) {
                occupied.add(
                        new BlockPos(cell.pos().getX(), floor.getY(), cell.pos().getZ()));
            }
        }
        // 只在内腔外、上下贯通的格子生成数据片。
        List<BlockPos> columns = new ArrayList<>();
        int radius = IntegratedMassFabricatorStructure.FIELD_WIDTH / 2;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) > CHAMBER_RADIUS && !occupied.contains(floor.offset(x, 0, z))) {
                    columns.add(new BlockPos(x, 0, z));
                }
            }
        }
        return columns;
    }

    static void render(PoseStack.Pose pose, MultiBufferSource buffers, double age, long seed) {
        if (age <= 0) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(DATA_SLICES);
        RandomSource random = RandomSource.create(seed);
        long firstWindow = (long) (Math.max(0, age - MAX_LIFETIME) / SPAWN_WINDOW_TICKS);
        long lastWindow = (long) (age / SPAWN_WINDOW_TICKS);
        for (long window = firstWindow; window <= lastWindow; window++) {
            random.setSeed(seed ^ (window * 0x9E3779B97F4A7C15L));
            double windowAge = age - window * SPAWN_WINDOW_TICKS;
            int spawnSpread = window == 0 ? INITIAL_SPAWN_TICKS : SPAWN_WINDOW_TICKS;
            renderWindow(pose, buffer, random, windowAge, spawnSpread, true);
            renderWindow(pose, buffer, random, windowAge, spawnSpread, false);
        }
    }

    private static void renderWindow(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            RandomSource random,
            double age,
            int spawnSpread,
            boolean rising) {
        int count = 2 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            double lifetime = age - random.nextFloat() * spawnSpread;
            float speed = Mth.lerp(random.nextFloat(), MIN_SPEED, 0.08F);
            float height = Mth.lerp(random.nextFloat(), 0.24F, MAX_SLICE_HEIGHT);
            float halfWidth = Mth.lerp(random.nextFloat(), 0.05F, 0.10F);
            float angle = random.nextFloat() * Mth.TWO_PI;
            BlockPos column = FLOW_COLUMNS.get(random.nextInt(FLOW_COLUMNS.size()));
            float jitter = 0.45F - halfWidth;
            float x = column.getX() + Mth.lerp(random.nextFloat(), -jitter, jitter);
            float z = column.getZ() + Mth.lerp(random.nextFloat(), -jitter, jitter);

            float travel = (float) (lifetime * speed);
            float top = rising ? BOTTOM + travel : TOP - travel + height;
            float bottom = Math.max(BOTTOM, top - height);
            top = Math.min(TOP, top);
            if (bottom < top) {
                renderSlice(pose, buffer, x, z, bottom, top, Mth.cos(angle) * halfWidth, Mth.sin(angle) * halfWidth);
            }
        }
    }

    private static void renderSlice(
            PoseStack.Pose pose, VertexConsumer buffer, float x, float z, float bottom, float top, float dx, float dz) {
        buffer.vertex(pose.pose(), x - dx, bottom, z - dz).color(SLICE_COLOR).endVertex();
        buffer.vertex(pose.pose(), x - dx, top, z - dz).color(SLICE_COLOR).endVertex();
        buffer.vertex(pose.pose(), x + dx, top, z + dz).color(SLICE_COLOR).endVertex();
        buffer.vertex(pose.pose(), x + dx, bottom, z + dz).color(SLICE_COLOR).endVertex();
    }
}
