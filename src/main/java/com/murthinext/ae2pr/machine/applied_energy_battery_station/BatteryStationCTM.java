package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.client.ctm.CTMMeshBuilder;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder;
import com.murthinext.ae2pr.client.ctm.MachineCTM;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// 变电站结构方块连接外观：整片同面连通区域共享同一条垂直中线
public final class BatteryStationCTM {

    private static final int MAX_RADIUS = 16;
    private static final int GRID_SIZE = MAX_RADIUS * 2 + 1;
    private static final int MAX_VISIT = 256;
    private static final int[] STEP_U = {-1, 1, 0, 0};
    private static final int[] STEP_V = {0, 0, -1, 1};

    private BatteryStationCTM() {}

    @Nullable
    public static List<BakedQuad> appearance(List<BakedQuad> quads, BlockAndTintGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!MachineCTM.connects(
                state, ModBlocks.BATTERY_STATION_STRUCTURE_BLOCK.get().defaultBlockState())) {
            return null;
        }
        int worldMask = MachineCTM.INSTANCE.mask(level, pos, state);
        List<BakedQuad> result = new ArrayList<>(quads.size() * 4);
        for (BakedQuad quad : quads) {
            TextureAtlasSprite base = quad.getSprite();
            TextureAtlasSprite atlas = CTMTextures.atlasFor(base);
            if (atlas == null) {
                result.add(quad);
                continue;
            }
            Direction uAxis = CTMMeshBuilder.uAxis(quad);
            Direction vAxis = CTMMeshBuilder.vAxis(quad);
            int[] bounds = verticalBounds(level, pos, state, quad.getDirection(), uAxis, vAxis);
            int upDist = -bounds[0];
            int downDist = bounds[1];
            int topPhase = upDist <= downDist ? 0 : 1;
            int bottomPhase = upDist < downDist ? 0 : 1;
            result.addAll(QuadrantCTMMeshBuilder.build(quad, base, atlas, worldMask, topPhase, bottomPhase));
        }
        return result;
    }

    // 返回同面连通区域相对当前位置的 {minV, maxV}
    private static int[] verticalBounds(
            BlockAndTintGetter level,
            BlockPos origin,
            BlockState self,
            Direction face,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis) {
        if (uAxis == null || vAxis == null) {
            return new int[] {0, 0};
        }
        boolean[][] visited = new boolean[GRID_SIZE][GRID_SIZE];
        int[] queueU = new int[MAX_VISIT];
        int[] queueV = new int[MAX_VISIT];
        int head = 0;
        int tail = 0;
        visited[MAX_RADIUS][MAX_RADIUS] = true;
        queueU[tail] = 0;
        queueV[tail] = 0;
        tail++;

        int minV = 0;
        int maxV = 0;
        int ux = uAxis.getStepX();
        int uy = uAxis.getStepY();
        int uz = uAxis.getStepZ();
        int vx = vAxis.getStepX();
        int vy = vAxis.getStepY();
        int vz = vAxis.getStepZ();
        int fx = face.getStepX();
        int fy = face.getStepY();
        int fz = face.getStepZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        while (head < tail) {
            int cu = queueU[head];
            int cv = queueV[head];
            head++;
            if (cv < minV) {
                minV = cv;
            }
            if (cv > maxV) {
                maxV = cv;
            }
            for (int d = 0; d < 4; d++) {
                int nu = cu + STEP_U[d];
                int nv = cv + STEP_V[d];
                if (nu < -MAX_RADIUS || nu > MAX_RADIUS || nv < -MAX_RADIUS || nv > MAX_RADIUS) {
                    continue;
                }
                int iu = nu + MAX_RADIUS;
                int iv = nv + MAX_RADIUS;
                if (visited[iu][iv] || tail >= MAX_VISIT) {
                    continue;
                }
                int wx = origin.getX() + nu * ux + nv * vx;
                int wy = origin.getY() + nu * uy + nv * vy;
                int wz = origin.getZ() + nu * uz + nv * vz;
                cursor.set(wx, wy, wz);
                if (!MachineCTM.connects(level.getBlockState(cursor), self)) {
                    continue;
                }
                cursor.set(wx + fx, wy + fy, wz + fz);
                if (MachineCTM.connects(level.getBlockState(cursor), self)) {
                    continue;
                }
                visited[iu][iv] = true;
                queueU[tail] = nu;
                queueV[tail] = nv;
                tail++;
            }
        }
        return new int[] {minV, maxV};
    }
}
