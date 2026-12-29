package com.murthinext.ae2pr.client.ctm;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.ctm.CTMMeshBuilder;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder.QuadrantTile;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder.QuadrantTileSelector;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// 致密物质框架运行态整体流动连接外观：沿相连框架整体按 8 格波长连续推进光流
final class DenseMatterFrameCTM {

    private static final ResourceLocation ACTIVE_EMISSIVE = Ids.of("block/feature/dense_matter_frame_active_emissive");
    private static final int PHASES = 8;
    private static final int ATLAS_GRID = 16;

    private static final int VERT_OUTER_ROW = 8;
    private static final int HORIZ_CONNECT_ROW = 10;
    private static final int HORIZ_OUTER_ROW = 12;
    private static final int CONST_ROW = 14;

    private static final int MAX_RADIUS = 16;
    private static final int MAX_VISIT = 128;
    private static final int SPAN_SIZE = MAX_RADIUS * 2 + 1;
    private static final int[] STEP_X = {-1, 1, 0, 0};
    private static final int[] STEP_Z = {0, 0, -1, 1};

    private enum FlowAxis {
        VERTICAL,
        X_BEAM,
        Z_PLANE,
        SINGLE
    }

    private DenseMatterFrameCTM() {}

    @Nullable
    static List<BakedQuad> appearance(List<BakedQuad> quads, BlockAndTintGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModBlocks.DENSE_MATTER_FRAME.get())
                || !state.getValue(FormedActiveBlock.FORMED)
                || !state.getValue(FormedActiveBlock.ACTIVE)) {
            return null;
        }
        TextureAtlasSprite activeBase = CTMTextures.baseSprite(ACTIVE_EMISSIVE);
        TextureAtlasSprite activeAtlas = activeBase == null ? null : CTMTextures.atlasFor(activeBase);
        if (activeBase == null || activeAtlas == null) {
            return null;
        }

        int worldMask = MachineCTM.INSTANCE.mask(level, pos, state);
        FlowAxis flowAxis = resolveFlowAxis(level, pos, state);

        List<BakedQuad> result = new ArrayList<>(quads.size() * 4);
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sprite = quad.getSprite();
            if (sprite == activeBase) {
                QuadrantTileSelector selector = selectorFor(quad, pos, flowAxis);
                result.addAll(QuadrantCTMMeshBuilder.build(
                        quad, activeBase, activeAtlas, worldMask, ATLAS_GRID, ATLAS_GRID, selector));
            } else {
                TextureAtlasSprite atlas = CTMTextures.atlasFor(sprite);
                if (atlas != null) {
                    result.addAll(QuadrantCTMMeshBuilder.build(quad, sprite, atlas, worldMask));
                } else {
                    result.add(quad);
                }
            }
        }
        return result;
    }

    // 快速判断连通框架是否具有垂直跨度；仅当纯水平单层时再按水平跨度决定流动主轴
    private static FlowAxis resolveFlowAxis(BlockAndTintGetter level, BlockPos origin, BlockState self) {
        if (hasVerticalNeighbor(
                level, origin.getX(), origin.getY(), origin.getZ(), self, new BlockPos.MutableBlockPos())) {
            return FlowAxis.VERTICAL;
        }

        boolean[][] visited = new boolean[SPAN_SIZE][SPAN_SIZE];
        int[] qx = new int[MAX_VISIT];
        int[] qz = new int[MAX_VISIT];
        int head = 0;
        int tail = 0;

        visited[MAX_RADIUS][MAX_RADIUS] = true;
        tail++;

        int minX = 0;
        int maxX = 0;
        int minZ = 0;
        int maxZ = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int baseY = origin.getY();

        while (head < tail) {
            int cx = qx[head];
            int cz = qz[head];
            head++;

            if (cx < minX) {
                minX = cx;
            }
            if (cx > maxX) {
                maxX = cx;
            }
            if (cz < minZ) {
                minZ = cz;
            }
            if (cz > maxZ) {
                maxZ = cz;
            }

            for (int d = 0; d < 4; d++) {
                int nx = cx + STEP_X[d];
                int nz = cz + STEP_Z[d];
                if (nx < -MAX_RADIUS || nx > MAX_RADIUS || nz < -MAX_RADIUS || nz > MAX_RADIUS) {
                    continue;
                }
                int ix = nx + MAX_RADIUS;
                int iz = nz + MAX_RADIUS;
                if (visited[ix][iz] || tail >= MAX_VISIT) {
                    continue;
                }
                int wx = origin.getX() + nx;
                int wz = origin.getZ() + nz;
                cursor.set(wx, baseY, wz);
                if (!MachineCTM.connects(level.getBlockState(cursor), self)) {
                    continue;
                }
                if (hasVerticalNeighbor(level, wx, baseY, wz, self, cursor)) {
                    return FlowAxis.VERTICAL;
                }
                visited[ix][iz] = true;
                qx[tail] = nx;
                qz[tail] = nz;
                tail++;
            }
        }

        int spanX = maxX - minX + 1;
        int spanZ = maxZ - minZ + 1;
        if (spanX == 1 && spanZ == 1) {
            return FlowAxis.SINGLE;
        }
        return spanZ == 1 ? FlowAxis.X_BEAM : FlowAxis.Z_PLANE;
    }

    private static boolean hasVerticalNeighbor(
            BlockAndTintGetter level, int x, int y, int z, BlockState self, BlockPos.MutableBlockPos cursor) {
        cursor.set(x, y + 1, z);
        if (MachineCTM.connects(level.getBlockState(cursor), self)) {
            return true;
        }
        cursor.set(x, y - 1, z);
        return MachineCTM.connects(level.getBlockState(cursor), self);
    }

    private static QuadrantTileSelector selectorFor(BakedQuad quad, BlockPos pos, FlowAxis flowAxis) {
        Direction face = quad.getDirection();
        Direction uAxis = CTMMeshBuilder.uAxis(quad);
        Direction vAxis = CTMMeshBuilder.vAxis(quad);

        return switch (flowAxis) {
            case VERTICAL -> {
                if (face == Direction.UP) {
                    yield constantSelector(Math.floorMod(pos.getY() + 1, PHASES));
                }
                if (face == Direction.DOWN) {
                    yield constantSelector(Math.floorMod(pos.getY(), PHASES));
                }
                yield verticalFlowSelector(Math.floorMod(pos.getY(), PHASES), false);
            }
            case X_BEAM -> {
                if (face == Direction.EAST) {
                    yield constantSelector(Math.floorMod(pos.getX() + 1, PHASES));
                }
                if (face == Direction.WEST) {
                    yield constantSelector(Math.floorMod(pos.getX(), PHASES));
                }
                boolean flipU = uAxis == Direction.WEST;
                yield horizontalFlowSelector(Math.floorMod(pos.getX(), PHASES), flipU);
            }
            case Z_PLANE -> {
                if (face == Direction.NORTH) {
                    yield constantSelector(Math.floorMod(-pos.getZ() + 1, PHASES));
                }
                if (face == Direction.SOUTH) {
                    yield constantSelector(Math.floorMod(-pos.getZ(), PHASES));
                }
                int phase = Math.floorMod(-pos.getZ(), PHASES);
                if (face == Direction.UP || face == Direction.DOWN) {
                    boolean flipV = vAxis == Direction.NORTH;
                    yield verticalFlowSelector(phase, flipV);
                }
                boolean flipU = uAxis == Direction.SOUTH;
                yield horizontalFlowSelector(phase, flipU);
            }
            case SINGLE -> constantSelector(Math.floorMod(pos.getY(), PHASES));
        };
    }

    private static QuadrantTileSelector verticalFlowSelector(int phase, boolean flipV) {
        int originCol = (phase % 4) * 4;
        int originRow = (phase / 4) * 4;
        return (qx, qy, horizontal, vertical, diagonal) -> {
            int srcQy = flipV ? 1 - qy : qy;
            if (!horizontal && !vertical) {
                return new QuadrantTile(phase * 2 + qx, VERT_OUTER_ROW + srcQy, false, flipV, false);
            }
            int colOffset;
            int rowOffset;
            if (horizontal && vertical) {
                colOffset = diagonal ? qx : qx + 2;
                rowOffset = diagonal ? srcQy : srcQy + 2;
            } else if (horizontal) {
                colOffset = qx;
                rowOffset = srcQy + 2;
            } else {
                colOffset = qx + 2;
                rowOffset = srcQy;
            }
            return new QuadrantTile(originCol + colOffset, originRow + rowOffset, false, flipV, false);
        };
    }

    private static QuadrantTileSelector horizontalFlowSelector(int phase, boolean flipU) {
        return (qx, qy, horizontal, vertical, diagonal) -> {
            int srcQx = flipU ? 1 - qx : qx;
            int rowBase = horizontal ? HORIZ_CONNECT_ROW : HORIZ_OUTER_ROW;
            return new QuadrantTile(phase * 2 + srcQx, rowBase + qy, flipU, false, false);
        };
    }

    private static QuadrantTileSelector constantSelector(int phase) {
        int baseCol = phase * 2;
        return (qx, qy, horizontal, vertical, diagonal) -> {
            boolean flipU = qx == 1;
            boolean flipV = qy == 1;
            if (!horizontal && !vertical) {
                return new QuadrantTile(baseCol + 1, CONST_ROW + 1, flipU, flipV, false);
            }
            if (horizontal && vertical) {
                return diagonal
                        ? new QuadrantTile(baseCol, CONST_ROW, flipU, flipV, false)
                        : new QuadrantTile(baseCol, CONST_ROW + 1, flipU, flipV, false);
            }
            return horizontal
                    ? new QuadrantTile(baseCol + 1, CONST_ROW, flipU, flipV, true)
                    : new QuadrantTile(baseCol + 1, CONST_ROW, flipU, flipV, false);
        };
    }
}
