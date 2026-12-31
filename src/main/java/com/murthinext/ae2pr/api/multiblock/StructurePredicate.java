package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleProvider;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

public abstract class StructurePredicate {

    private int minCount;
    private int maxCount = -1;
    private final List<RelativeDirection> facings = new ArrayList<>();
    private final List<RelativeDirection> axes = new ArrayList<>();

    public StructurePredicate minCount(int minCount) {
        this.minCount = minCount;
        return this;
    }

    // -1 表示不限制
    public StructurePredicate maxCount(int maxCount) {
        this.maxCount = maxCount;
        return this;
    }

    public int minCount() {
        return minCount;
    }

    public int maxCount() {
        return maxCount;
    }

    boolean hasCountConstraint() {
        return minCount > 0 || maxCount >= 0;
    }

    void collectCounted(List<StructurePredicate> result) {
        if (hasCountConstraint()) {
            result.add(this);
        }
    }

    boolean watchesNeighbors() {
        return false;
    }

    // 方块朝向必须是这些相对方向之一
    public StructurePredicate facing(RelativeDirection... allowed) {
        facings.addAll(List.of(allowed));
        return this;
    }

    // 方块朝向轴必须是这些相对方向的轴之一
    public StructurePredicate axis(RelativeDirection... allowed) {
        axes.addAll(List.of(allowed));
        return this;
    }

    public boolean hasOrientation() {
        return !facings.isEmpty() || !axes.isEmpty();
    }

    // 方块类型与数量是否命中，不考虑朝向
    @Nullable
    public abstract StructurePredicate testBlock(Level level, BlockPos pos, BlockState state);

    // 类型与朝向同时命中才算匹配
    @Nullable
    public StructurePredicate test(Level level, BlockPos pos, BlockState state, StructureOrientation orientation) {
        StructurePredicate matched = testBlock(level, pos, state);
        return matched != null && oriented(state, orientation) ? matched : null;
    }

    StructureDiagnostic.CellStatus diagnoseMismatch(
            Level level, BlockPos pos, BlockState state, StructureOrientation orientation) {
        if (state.isAir()) {
            return StructureDiagnostic.CellStatus.MISSING;
        }
        return testBlock(level, pos, state) != null
                ? StructureDiagnostic.CellStatus.WRONG_ORIENTATION
                : StructureDiagnostic.CellStatus.WRONG_BLOCK;
    }

    // 匹配并记录路径上带数量约束的节点，避免在共享谓词实例上写可变状态
    @Nullable
    StructurePredicate match(
            Level level,
            BlockPos pos,
            BlockState state,
            StructureOrientation orientation,
            List<StructurePredicate> countedTrail) {
        StructurePredicate matched = test(level, pos, state, orientation);
        if (matched != null && matched.hasCountConstraint()) {
            countedTrail.add(matched);
        }
        return matched;
    }

    public void collectModules(BlockPos pos, BlockState state, List<ModuleInstance> modules) {}

    public boolean acceptsModule(ModuleType type) {
        return false;
    }

    // 匹配任意方块，不参与计数与诊断
    public boolean isAny() {
        return false;
    }

    public StructurePredicate or(StructurePredicate other) {
        return new Or(List.of(this, other));
    }

    // 全部叶子谓词，用于重置计数与数量校验
    public List<StructurePredicate> leaves() {
        return List.of(this);
    }

    public List<Block> previewBlocks() {
        return List.of();
    }

    public BlockState orient(BlockState state, StructureOrientation orientation) {
        return applyAxes(applyFacing(state, orientation), orientation);
    }

    protected final List<RelativeDirection> facings() {
        return facings;
    }

    protected final List<RelativeDirection> axes() {
        return axes;
    }

    protected final boolean oriented(BlockState state, StructureOrientation orientation) {
        return facingMatched(state, orientation) && axisMatched(state, orientation);
    }

    private BlockState applyFacing(BlockState state, StructureOrientation orientation) {
        if (facings.isEmpty()) {
            return state;
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.setValue(BlockStateProperties.FACING, orientation.direction(facings.get(0)));
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            for (RelativeDirection relative : facings) {
                Direction direction = orientation.direction(relative);
                if (direction.getAxis().isHorizontal()) {
                    return state.setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
                }
            }
        }
        return state;
    }

    private BlockState applyAxes(BlockState state, StructureOrientation orientation) {
        if (axes.isEmpty()) {
            return state;
        }
        Direction direction = orientation.direction(axes.get(0));
        Direction.Axis axis = direction.getAxis();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
            return axis.isHorizontal() ? state.setValue(BlockStateProperties.HORIZONTAL_AXIS, axis) : state;
        }
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            return state.setValue(BlockStateProperties.AXIS, axis);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.setValue(BlockStateProperties.FACING, direction);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && axis.isHorizontal()) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
        }
        return state;
    }

    private boolean facingMatched(BlockState state, StructureOrientation orientation) {
        if (facings.isEmpty()) {
            return true;
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return contains(orientation, facings, state.getValue(BlockStateProperties.FACING));
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return contains(orientation, facings, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        }
        return true;
    }

    private boolean axisMatched(BlockState state, StructureOrientation orientation) {
        if (axes.isEmpty()) {
            return true;
        }
        Set<Direction.Axis> allowed = EnumSet.noneOf(Direction.Axis.class);
        for (RelativeDirection relative : axes) {
            allowed.add(orientation.direction(relative).getAxis());
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
            return allowed.contains(state.getValue(BlockStateProperties.HORIZONTAL_AXIS));
        }
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            return allowed.contains(state.getValue(BlockStateProperties.AXIS));
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return allowed.contains(state.getValue(BlockStateProperties.FACING).getAxis());
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return allowed.contains(
                    state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis());
        }
        return true;
    }

    private static boolean contains(
            StructureOrientation orientation, List<RelativeDirection> facings, Direction value) {
        for (RelativeDirection relative : facings) {
            if (orientation.direction(relative) == value) {
                return true;
            }
        }
        return false;
    }

    public static StructurePredicate blocks(Block... blocks) {
        return new Blocks(new LinkedHashSet<>(List.of(blocks)));
    }

    public static StructurePredicate casing(Block casing) {
        return casing(casing, 0);
    }

    public static StructurePredicate casing(Block casing, int minCasingCount) {
        return blocks(casing).minCount(minCasingCount);
    }

    public static StructurePredicate casingWith(Block casing, CasingPart... parts) {
        return casingWith(casing, 0, parts);
    }

    public static StructurePredicate casingWith(Block casing, int minCasingCount, CasingPart... parts) {
        StructurePredicate predicate = casing(casing, minCasingCount);
        for (CasingPart part : parts) {
            for (StructurePredicate leaf : part.predicates()) {
                predicate = predicate.or(leaf);
            }
        }
        return predicate;
    }

    public static StructurePredicate dataLinkHatch() {
        Block hatch = StructureHook.dataLinkHatch();
        if (hatch == null) {
            throw new IllegalStateException("Data link hatch not registered in StructureHook");
        }
        return blocks(hatch);
    }

    // 机壳格可接受的仓室大类
    public enum CasingPart {
        MACHINE_PARTS,
        PATTERN_BUFFER,
        NETWORK_ACCESS,
        DATA_LINK,
        EXTERNAL,
        ALL;

        private List<StructurePredicate> predicates() {
            if (this == ALL) {
                List<StructurePredicate> result = new ArrayList<>();
                for (CasingPart part : values()) {
                    if (part != ALL) {
                        result.addAll(part.predicates());
                    }
                }
                return result;
            }
            StructurePredicate leaf = switch (this) {
                case MACHINE_PARTS -> blocksOrNull(StructureHook.parts());
                case PATTERN_BUFFER -> blocksOrNull(StructureHook.patternBuffers());
                case NETWORK_ACCESS -> limitedHatch(StructureHook.networkAccessHatch());
                case DATA_LINK -> limitedHatch(StructureHook.dataLinkHatch());
                case EXTERNAL -> ExternalPart.INSTANCE;
                case ALL -> null;
            };
            return leaf == null ? List.of() : List.of(leaf);
        }

        @Nullable
        private static StructurePredicate blocksOrNull(List<Block> list) {
            return list.isEmpty() ? null : blocks(list.toArray(Block[]::new));
        }

        @Nullable
        private static StructurePredicate limitedHatch(@Nullable Block hatch) {
            return hatch == null ? null : blocks(hatch).maxCount(1);
        }
    }

    // 管道格：按实际连接纹理判定相邻管段是否连通，朝向提示仅用于搭建与预览摆姿
    public static StructurePredicate pipe(Block pipe, RelativeDirection... orientAxes) {
        return new Pipe(pipe, orientAxes);
    }

    // 模块插槽：接受基础方块或提供允许功能的模块方块
    public static StructurePredicate moduleSlot(Block base, ModuleType... allowed) {
        return new ModuleSlot(base, Set.of(allowed), 1);
    }

    // 必填模块插槽：只接受允许功能的模块方块
    public static StructurePredicate moduleSlot(ModuleType... allowed) {
        return new ModuleSlot(null, Set.of(allowed), 1);
    }

    // 带最低等级要求的必填模块插槽
    public static StructurePredicate moduleSlot(ModuleType type, int minLevel) {
        if (minLevel < 1) {
            throw new IllegalArgumentException("Module minimum level must be >= 1: " + minLevel);
        }
        return new ModuleSlot(null, Set.of(type), minLevel);
    }

    public static StructurePredicate any() {
        return Any.INSTANCE;
    }

    // 方块集合谓词
    private static final class Blocks extends StructurePredicate {

        private final Set<Block> blocks;

        private Blocks(Set<Block> blocks) {
            this.blocks = blocks;
        }

        @Nullable
        @Override
        public StructurePredicate testBlock(Level level, BlockPos pos, BlockState state) {
            return blocks.contains(state.getBlock()) ? this : null;
        }

        @Override
        public List<Block> previewBlocks() {
            return List.copyOf(blocks);
        }
    }

    // 管道谓词：与连接纹理共用判定，相邻管段只要任一方轴向匹配即视为已连接
    private static final class Pipe extends StructurePredicate {

        private final Block pipe;

        private Pipe(Block pipe, RelativeDirection... orientAxes) {
            this.pipe = pipe;
            if (orientAxes.length > 0) {
                axis(orientAxes);
            }
        }

        @Nullable
        @Override
        public StructurePredicate testBlock(Level level, BlockPos pos, BlockState state) {
            if (!state.is(pipe)) {
                return null;
            }
            for (Direction dir : Direction.values()) {
                BlockState neighbor = level.getBlockState(pos.relative(dir));
                if (neighbor.getBlock() == pipe && !connects(state, neighbor, dir)) {
                    return null;
                }
            }
            return this;
        }

        @Override
        public StructurePredicate test(Level level, BlockPos pos, BlockState state, StructureOrientation orientation) {
            return testBlock(level, pos, state);
        }

        @Override
        StructureDiagnostic.CellStatus diagnoseMismatch(
                Level level, BlockPos pos, BlockState state, StructureOrientation orientation) {
            if (state.isAir()) {
                return StructureDiagnostic.CellStatus.MISSING;
            }
            return state.is(pipe)
                    ? StructureDiagnostic.CellStatus.PIPE_DISCONNECTED
                    : StructureDiagnostic.CellStatus.WRONG_BLOCK;
        }

        @Override
        boolean watchesNeighbors() {
            return true;
        }

        @Override
        public List<Block> previewBlocks() {
            return List.of(pipe);
        }

        private static boolean connects(BlockState self, BlockState neighbor, Direction dir) {
            Direction.Axis axis = dir.getAxis();
            return axis == self.getValue(BlockStateProperties.FACING).getAxis()
                    || axis == neighbor.getValue(BlockStateProperties.FACING).getAxis();
        }
    }

    // 模块插槽谓词：基础方块（如有）不计模块，模块方块计入并收集
    private static final class ModuleSlot extends StructurePredicate {

        @Nullable
        private final Block base;

        private final Set<ModuleType> allowed;
        private final int minLevel;

        private ModuleSlot(@Nullable Block base, Set<ModuleType> allowed, int minLevel) {
            this.base = base;
            this.allowed = allowed;
            this.minLevel = minLevel;
        }

        @Nullable
        @Override
        public StructurePredicate testBlock(Level level, BlockPos pos, BlockState state) {
            if (base != null && state.is(base)) {
                return this;
            }
            return state.getBlock() instanceof ModuleProvider provider
                            && allowed.contains(provider.moduleDefinition().type())
                            && provider.moduleDefinition().level() >= minLevel
                    ? this
                    : null;
        }

        @Override
        public void collectModules(BlockPos pos, BlockState state, List<ModuleInstance> modules) {
            if (state.getBlock() instanceof ModuleProvider provider) {
                modules.add(new ModuleInstance(pos, state.getBlock(), provider.moduleDefinition()));
            }
        }

        @Override
        public boolean acceptsModule(ModuleType type) {
            return allowed.contains(type);
        }

        @Override
        public List<Block> previewBlocks() {
            List<Block> result = new ArrayList<>();
            if (base != null) {
                result.add(base);
            }
            BuiltInRegistries.BLOCK.stream()
                    .filter(block -> block instanceof ModuleProvider provider
                            && allowed.contains(provider.moduleDefinition().type())
                            && provider.moduleDefinition().level() >= minLevel)
                    .sorted(Comparator.comparingInt((Block block) ->
                                    ((ModuleProvider) block).moduleDefinition().level())
                            .thenComparing(block ->
                                    BuiltInRegistries.BLOCK.getKey(block).toString()))
                    .forEach(result::add);
            return List.copyOf(result);
        }
    }

    // 或组合谓词：返回第一个命中的叶子
    private static final class Or extends StructurePredicate {

        private final List<StructurePredicate> parts;

        private Or(List<StructurePredicate> parts) {
            this.parts = parts;
        }

        @Nullable
        @Override
        public StructurePredicate testBlock(Level level, BlockPos pos, BlockState state) {
            for (StructurePredicate part : parts) {
                StructurePredicate matched = part.testBlock(level, pos, state);
                if (matched != null) {
                    return matched;
                }
            }
            return null;
        }

        // 组自身与命中的叶子都需满足朝向要求
        @Nullable
        @Override
        public StructurePredicate test(Level level, BlockPos pos, BlockState state, StructureOrientation orientation) {
            if (!oriented(state, orientation)) {
                return null;
            }
            for (StructurePredicate part : parts) {
                StructurePredicate matched = part.test(level, pos, state, orientation);
                if (matched != null) {
                    return matched;
                }
            }
            return null;
        }

        @Override
        StructureDiagnostic.CellStatus diagnoseMismatch(
                Level level, BlockPos pos, BlockState state, StructureOrientation orientation) {
            if (state.isAir()) {
                return StructureDiagnostic.CellStatus.MISSING;
            }
            if (testBlock(level, pos, state) != null) {
                return StructureDiagnostic.CellStatus.WRONG_ORIENTATION;
            }
            for (StructurePredicate part : parts) {
                StructureDiagnostic.CellStatus status = part.diagnoseMismatch(level, pos, state, orientation);
                if (status == StructureDiagnostic.CellStatus.PIPE_DISCONNECTED
                        || status == StructureDiagnostic.CellStatus.WRONG_ORIENTATION) {
                    return status;
                }
            }
            return StructureDiagnostic.CellStatus.WRONG_BLOCK;
        }

        @Nullable
        @Override
        StructurePredicate match(
                Level level,
                BlockPos pos,
                BlockState state,
                StructureOrientation orientation,
                List<StructurePredicate> countedTrail) {
            if (!oriented(state, orientation)) {
                return null;
            }
            for (StructurePredicate part : parts) {
                StructurePredicate matched = part.match(level, pos, state, orientation, countedTrail);
                if (matched != null) {
                    if (hasCountConstraint()) {
                        countedTrail.add(this);
                    }
                    return matched;
                }
            }
            return null;
        }

        @Override
        public StructurePredicate or(StructurePredicate other) {
            if (!hasCountConstraint() && facings().isEmpty() && axes().isEmpty()) {
                List<StructurePredicate> combined = new ArrayList<>(parts.size() + 1);
                combined.addAll(parts);
                combined.add(other);
                return new Or(List.copyOf(combined));
            }
            return super.or(other);
        }

        @Override
        void collectCounted(List<StructurePredicate> result) {
            super.collectCounted(result);
            for (StructurePredicate part : parts) {
                part.collectCounted(result);
            }
        }

        @Override
        boolean watchesNeighbors() {
            return parts.stream().anyMatch(StructurePredicate::watchesNeighbors);
        }

        @Override
        public List<StructurePredicate> leaves() {
            List<StructurePredicate> result = new ArrayList<>();
            for (StructurePredicate part : parts) {
                result.addAll(part.leaves());
            }
            return result;
        }

        @Override
        public List<Block> previewBlocks() {
            return parts.stream()
                    .flatMap(part -> part.previewBlocks().stream())
                    .distinct()
                    .toList();
        }

        @Override
        public boolean acceptsModule(ModuleType type) {
            return parts.stream().anyMatch(part -> part.acceptsModule(type));
        }

        @Override
        public boolean hasOrientation() {
            return super.hasOrientation() || parts.stream().anyMatch(StructurePredicate::hasOrientation);
        }

        // 朝向要求可能挂在组内某一片上，取第一个有要求的叶子来摆姿态
        @Override
        public BlockState orient(BlockState state, StructureOrientation orientation) {
            if (!facings().isEmpty() || !axes().isEmpty()) {
                return super.orient(state, orientation);
            }
            for (StructurePredicate part : parts) {
                if (part.hasOrientation()) {
                    return part.orient(state, orientation);
                }
            }
            return state;
        }
    }

    // 外部模组仓室谓词：不参与预览与摆放，运行期按挂钩判定
    private static final class ExternalPart extends StructurePredicate {

        private static final ExternalPart INSTANCE = new ExternalPart();

        @Nullable
        @Override
        public StructurePredicate testBlock(Level level, BlockPos pos, BlockState state) {
            return ExternalPartHook.matches(level, pos, state) ? this : null;
        }
    }

    // 任意方块谓词
    private static final class Any extends StructurePredicate {

        private static final Any INSTANCE = new Any();

        @Override
        public StructurePredicate minCount(int minCount) {
            throw new UnsupportedOperationException("Any predicate cannot be constrained");
        }

        @Override
        public StructurePredicate maxCount(int maxCount) {
            throw new UnsupportedOperationException("Any predicate cannot be constrained");
        }

        @Override
        public StructurePredicate facing(RelativeDirection... allowed) {
            throw new UnsupportedOperationException("Any predicate cannot be constrained");
        }

        @Override
        public StructurePredicate axis(RelativeDirection... allowed) {
            throw new UnsupportedOperationException("Any predicate cannot be constrained");
        }

        @Nullable
        @Override
        public StructurePredicate testBlock(Level level, BlockPos pos, BlockState state) {
            return this;
        }

        @Override
        public boolean isAny() {
            return true;
        }
    }
}
