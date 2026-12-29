package com.murthinext.ae2pr.api.client.ctm;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 连通域有界遍历工具：基于位置谓词计算连通面边界或收集成员，兼容方块与非方块部件（如 AE2 部件）。
 */
@OnlyIn(Dist.CLIENT)
public final class CTMRegion {

    private static final int[] STEP_U = {-1, 1, 0, 0};
    private static final int[] STEP_V = {0, 0, -1, 1};

    public record PlaneBounds(int minU, int maxU, int minV, int maxV, int count) {

        public int spanU() {
            return maxU - minU + 1;
        }

        public int spanV() {
            return maxV - minV + 1;
        }
    }

    private CTMRegion() {}

    public static PlaneBounds scanPlane(
            BlockPos origin,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis,
            int maxRadius,
            int maxVisit,
            Predicate<BlockPos> member) {
        PlaneBounds bounds = scanPlane(origin, uAxis, vAxis, maxRadius, maxVisit, member, null);
        return bounds != null ? bounds : new PlaneBounds(0, 0, 0, 0, 1);
    }

    // 沿 uAxis / vAxis 平面做有界 BFS；当 abortIf 命中时提前中断并返回 null
    @Nullable
    public static PlaneBounds scanPlane(
            BlockPos origin,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis,
            int maxRadius,
            int maxVisit,
            Predicate<BlockPos> member,
            @Nullable Predicate<BlockPos> abortIf) {
        if (abortIf != null && abortIf.test(origin)) {
            return null;
        }
        if (uAxis == null || vAxis == null || maxRadius <= 0 || maxVisit <= 1) {
            return new PlaneBounds(0, 0, 0, 0, 1);
        }

        int gridSize = maxRadius * 2 + 1;
        boolean[][] visited = new boolean[gridSize][gridSize];
        int[] queueU = new int[maxVisit];
        int[] queueV = new int[maxVisit];
        int head = 0;
        int tail = 0;

        visited[maxRadius][maxRadius] = true;
        tail++;

        int minU = 0;
        int maxU = 0;
        int minV = 0;
        int maxV = 0;

        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int ux = uAxis.getStepX();
        int uy = uAxis.getStepY();
        int uz = uAxis.getStepZ();
        int vx = vAxis.getStepX();
        int vy = vAxis.getStepY();
        int vz = vAxis.getStepZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        while (head < tail) {
            int cu = queueU[head];
            int cv = queueV[head];
            head++;

            if (cu < minU) {
                minU = cu;
            }
            if (cu > maxU) {
                maxU = cu;
            }
            if (cv < minV) {
                minV = cv;
            }
            if (cv > maxV) {
                maxV = cv;
            }

            for (int d = 0; d < 4; d++) {
                int nu = cu + STEP_U[d];
                int nv = cv + STEP_V[d];
                if (nu < -maxRadius || nu > maxRadius || nv < -maxRadius || nv > maxRadius) {
                    continue;
                }
                int iu = nu + maxRadius;
                int iv = nv + maxRadius;
                if (visited[iu][iv] || tail >= maxVisit) {
                    continue;
                }
                int wx = ox + nu * ux + nv * vx;
                int wy = oy + nu * uy + nv * vy;
                int wz = oz + nu * uz + nv * vz;
                cursor.set(wx, wy, wz);
                if (!member.test(cursor)) {
                    continue;
                }
                if (abortIf != null && abortIf.test(cursor)) {
                    return null;
                }
                visited[iu][iv] = true;
                queueU[tail] = nu;
                queueV[tail] = nv;
                tail++;
            }
        }
        return new PlaneBounds(minU, maxU, minV, maxV, tail);
    }

    public static List<BlockPos> collectPlane(
            BlockPos origin,
            Direction uAxis,
            Direction vAxis,
            int maxRadius,
            int maxVisit,
            Predicate<BlockPos> member) {
        List<BlockPos> collected = new ArrayList<>();
        if (!member.test(origin) || maxRadius <= 0 || maxVisit <= 0) {
            return collected;
        }

        int gridSize = maxRadius * 2 + 1;
        boolean[][] visited = new boolean[gridSize][gridSize];
        int[] queueU = new int[maxVisit];
        int[] queueV = new int[maxVisit];
        int head = 0;
        int tail = 0;

        visited[maxRadius][maxRadius] = true;
        tail++;

        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int ux = uAxis.getStepX();
        int uy = uAxis.getStepY();
        int uz = uAxis.getStepZ();
        int vx = vAxis.getStepX();
        int vy = vAxis.getStepY();
        int vz = vAxis.getStepZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        while (head < tail) {
            int cu = queueU[head];
            int cv = queueV[head];
            head++;
            collected.add(new BlockPos(ox + cu * ux + cv * vx, oy + cu * uy + cv * vy, oz + cu * uz + cv * vz));

            for (int d = 0; d < 4; d++) {
                int nu = cu + STEP_U[d];
                int nv = cv + STEP_V[d];
                if (nu < -maxRadius || nu > maxRadius || nv < -maxRadius || nv > maxRadius) {
                    continue;
                }
                int iu = nu + maxRadius;
                int iv = nv + maxRadius;
                if (visited[iu][iv] || tail >= maxVisit) {
                    continue;
                }
                cursor.set(ox + nu * ux + nv * vx, oy + nu * uy + nv * vy, oz + nu * uz + nv * vz);
                if (!member.test(cursor)) {
                    continue;
                }
                visited[iu][iv] = true;
                queueU[tail] = nu;
                queueV[tail] = nv;
                tail++;
            }
        }
        return collected;
    }
}
