package com.murthinext.ae2pr.api.client.ctm;

import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder.QuadrantTile;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder.QuadrantTileSelector;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 全局流光象限 CTM：根据连通域整体拓扑决定流动主轴，并按世界坐标相位从 16×16（8 相位）象限图集连续切片。
 */
@OnlyIn(Dist.CLIENT)
public final class FlowCTM {

    public static final int PHASES = 8;
    public static final int ATLAS_GRID = 16;

    public static final int DEFAULT_MAX_RADIUS = 16;
    public static final int DEFAULT_MAX_VISIT = 128;

    private static final int VERT_OUTER_ROW = 8;
    private static final int HORIZ_CONNECT_ROW = 10;
    private static final int HORIZ_OUTER_ROW = 12;
    private static final int CONST_ROW = 14;

    public enum FlowAxis {
        VERTICAL,
        X_BEAM,
        Z_PLANE,
        SINGLE
    }

    // 不可变全局流光快照，可直接存入 ModelData 供后台区块构建或 AE2 部件模型缓存
    public record State(int worldMask, int phaseX, int phaseY, int phaseNegZ, FlowAxis flowAxis) {

        public static final State ISOLATED = new State(CTMMask.NONE, 0, 0, 0, FlowAxis.SINGLE);

        public static State of(int worldMask, BlockPos pos, FlowAxis flowAxis) {
            return new State(
                    worldMask,
                    Math.floorMod(pos.getX(), PHASES),
                    Math.floorMod(pos.getY(), PHASES),
                    Math.floorMod(-pos.getZ(), PHASES),
                    flowAxis);
        }

        public static State resolve(BlockPos origin, Predicate<BlockPos> member, boolean allowVertical) {
            int worldMask = CTMMask.compute(origin, member);
            FlowAxis axis = resolveAxis(origin, member, allowVertical);
            return of(worldMask, origin, axis);
        }
    }

    private FlowCTM() {}

    public static FlowAxis resolveAxis(BlockPos origin, Predicate<BlockPos> member, boolean allowVertical) {
        return resolveAxis(origin, member, allowVertical, DEFAULT_MAX_RADIUS, DEFAULT_MAX_VISIT);
    }

    public static FlowAxis resolveAxis(
            BlockPos origin, Predicate<BlockPos> member, boolean allowVertical, int maxRadius, int maxVisit) {
        Predicate<BlockPos> abortIf = null;
        if (allowVertical) {
            BlockPos.MutableBlockPos verticalCursor = new BlockPos.MutableBlockPos();
            abortIf = pos -> {
                verticalCursor.set(pos.getX(), pos.getY() + 1, pos.getZ());
                if (member.test(verticalCursor)) {
                    return true;
                }
                verticalCursor.set(pos.getX(), pos.getY() - 1, pos.getZ());
                return member.test(verticalCursor);
            };
        }

        CTMRegion.PlaneBounds bounds =
                CTMRegion.scanPlane(origin, Direction.EAST, Direction.SOUTH, maxRadius, maxVisit, member, abortIf);
        if (bounds == null) {
            return FlowAxis.VERTICAL;
        }
        if (bounds.spanU() == 1 && bounds.spanV() == 1) {
            return FlowAxis.SINGLE;
        }
        return bounds.spanV() == 1 ? FlowAxis.X_BEAM : FlowAxis.Z_PLANE;
    }

    public static List<BakedQuad> build(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            BlockPos pos,
            FlowAxis flowAxis) {
        return build(
                quad,
                base,
                atlas,
                State.of(worldMask, pos, flowAxis),
                quad.getDirection(),
                CTMMeshBuilder.uAxis(quad),
                CTMMeshBuilder.vAxis(quad));
    }

    public static List<BakedQuad> build(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            State state,
            Direction face,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis) {
        QuadrantTileSelector selector = selectorFor(face, uAxis, vAxis, state);
        return QuadrantCTMMeshBuilder.build(
                quad, base, atlas, state.worldMask(), ATLAS_GRID, ATLAS_GRID, uAxis, vAxis, selector);
    }

    private static QuadrantTileSelector selectorFor(
            Direction face, @Nullable Direction uAxis, @Nullable Direction vAxis, State state) {
        return switch (state.flowAxis()) {
            case VERTICAL -> {
                if (face == Direction.UP) {
                    yield constantSelector(Math.floorMod(state.phaseY() + 1, PHASES));
                }
                if (face == Direction.DOWN) {
                    yield constantSelector(state.phaseY());
                }
                yield verticalFlowSelector(state.phaseY(), false);
            }
            case X_BEAM -> {
                if (face == Direction.EAST) {
                    yield constantSelector(Math.floorMod(state.phaseX() + 1, PHASES));
                }
                if (face == Direction.WEST) {
                    yield constantSelector(state.phaseX());
                }
                yield horizontalFlowSelector(state.phaseX(), uAxis == Direction.WEST);
            }
            case Z_PLANE -> {
                if (face == Direction.NORTH) {
                    yield constantSelector(Math.floorMod(state.phaseNegZ() + 1, PHASES));
                }
                if (face == Direction.SOUTH) {
                    yield constantSelector(state.phaseNegZ());
                }
                if (face == Direction.UP || face == Direction.DOWN) {
                    yield verticalFlowSelector(state.phaseNegZ(), vAxis == Direction.NORTH);
                }
                yield horizontalFlowSelector(state.phaseNegZ(), uAxis == Direction.SOUTH);
            }
            case SINGLE -> constantSelector(state.phaseY());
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
