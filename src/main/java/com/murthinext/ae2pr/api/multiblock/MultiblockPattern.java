package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class MultiblockPattern {

    private record Slice(String[] rows, int minRepeats, int maxRepeats, boolean repeatable) {}

    private final RelativeDirection sliceDir;
    private final RelativeDirection stringDir;
    private final RelativeDirection charDir;
    private final List<Slice> slices;
    private final Map<Character, StructurePredicate> predicates;
    private final List<StructurePredicate> counted;
    private final Map<StructurePredicate, Integer> countIndex;
    private final boolean hasNeighborWatched;
    private final int rows;
    private final int cols;
    private final int originSlice;
    private final int originRow;
    private final int originCol;
    private final int minRepeatSlices;
    private final int maxRepeatSlices;

    private MultiblockPattern(
            RelativeDirection sliceDir,
            RelativeDirection stringDir,
            RelativeDirection charDir,
            List<Slice> slices,
            Map<Character, StructurePredicate> predicates,
            List<StructurePredicate> counted,
            int rows,
            int cols,
            int originSlice,
            int originRow,
            int originCol) {
        this.sliceDir = sliceDir;
        this.stringDir = stringDir;
        this.charDir = charDir;
        this.slices = slices;
        this.predicates = predicates;
        Map<StructurePredicate, Integer> index = new IdentityHashMap<>();
        List<StructurePredicate> uniqueCounted = new ArrayList<>(counted.size());
        for (StructurePredicate node : counted) {
            if (index.putIfAbsent(node, uniqueCounted.size()) == null) {
                uniqueCounted.add(node);
            }
        }
        this.counted = List.copyOf(uniqueCounted);
        this.countIndex = index;
        this.hasNeighborWatched = predicates.values().stream().anyMatch(StructurePredicate::watchesNeighbors);
        this.rows = rows;
        this.cols = cols;
        this.originSlice = originSlice;
        this.originRow = originRow;
        this.originCol = originCol;
        this.minRepeatSlices = slices.stream()
                .filter(Slice::repeatable)
                .mapToInt(Slice::minRepeats)
                .sum();
        long maxRepeats = slices.stream()
                .filter(Slice::repeatable)
                .mapToLong(Slice::maxRepeats)
                .sum();
        this.maxRepeatSlices = (int) Math.min(maxRepeats, Integer.MAX_VALUE);
    }

    public static Builder builder(RelativeDirection sliceDir, RelativeDirection stringDir, RelativeDirection charDir) {
        return new Builder(sliceDir, stringDir, charDir);
    }

    public int minRepeatSlices() {
        return minRepeatSlices;
    }

    public int maxRepeatSlices() {
        return maxRepeatSlices;
    }

    public StructurePredicate predicate(char symbol) {
        return predicates.get(symbol);
    }

    boolean hasNeighborWatched() {
        return hasNeighborWatched;
    }

    List<BlockPos> neighborWatchedCells(
            BlockPos controllerPos, Direction front, Direction up, Mirror mirror, int repeatSlices) {
        if (!hasNeighborWatched) {
            return List.of();
        }
        List<BlockPos> result = new ArrayList<>();
        for (PatternCell cell : patternCells(controllerPos, front, up, mirror, repeatSlices)) {
            if (predicates.get(cell.symbol()).watchesNeighbors()) {
                result.add(cell.pos());
            }
        }
        return result;
    }

    public Comparator<BlockPos> posComparator(Direction front, Direction up, Mirror mirror) {
        return sliceDir.getPosComparator(front, up, mirror)
                .thenComparing(stringDir.getPosComparator(front, up, mirror))
                .thenComparing(charDir.getPosComparator(front, up, mirror));
    }

    public record PatternCell(BlockPos pos, char symbol, int slice, int row, int col) {}

    @FunctionalInterface
    public interface CellConsumer {
        void accept(int x, int y, int z, char symbol);
    }

    public Set<Character> usedSymbols() {
        Set<Character> result = new LinkedHashSet<>();
        for (Slice slice : slices) {
            for (int r = 0; r < rows; r++) {
                String row = slice.rows()[r];
                for (int c = 0; c < cols; c++) {
                    char symbol = row.charAt(c);
                    if (!predicates.get(symbol).isAny()) {
                        result.add(symbol);
                    }
                }
            }
        }
        return result;
    }

    public Map<Character, Integer> symbolCounts(int repeatSlices) {
        int[] repeats = expandCounts(repeatSlices);
        Map<Character, Integer> totals = new LinkedHashMap<>();
        for (int i = 0; i < slices.size(); i++) {
            int repeatCount = repeats[i];
            if (repeatCount <= 0) {
                continue;
            }
            Slice slice = slices.get(i);
            for (int r = 0; r < rows; r++) {
                String row = slice.rows()[r];
                for (int c = 0; c < cols; c++) {
                    char symbol = row.charAt(c);
                    if (!predicates.get(symbol).isAny()) {
                        totals.merge(symbol, repeatCount, Integer::sum);
                    }
                }
            }
        }
        return totals;
    }

    public void forEachCell(
            BlockPos controllerPos,
            Direction front,
            Direction up,
            Mirror mirror,
            int repeatSlices,
            CellConsumer consumer) {
        Direction sliceFacing = sliceDir.getFacing(front, up, mirror);
        Direction stringFacing = stringDir.getFacing(front, up, mirror);
        Direction charFacing = charDir.getFacing(front, up, mirror);
        int sx = sliceFacing.getStepX();
        int sy = sliceFacing.getStepY();
        int sz = sliceFacing.getStepZ();
        int rx = stringFacing.getStepX();
        int ry = stringFacing.getStepY();
        int rz = stringFacing.getStepZ();
        int cx = charFacing.getStepX();
        int cy = charFacing.getStepY();
        int cz = charFacing.getStepZ();
        int baseX = controllerPos.getX() - sx * originSlice - rx * originRow - cx * originCol;
        int baseY = controllerPos.getY() - sy * originSlice - ry * originRow - cy * originCol;
        int baseZ = controllerPos.getZ() - sz * originSlice - rz * originRow - cz * originCol;
        int[] repeats = expandCounts(repeatSlices);
        int sliceIndex = 0;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            for (int rep = 0; rep < repeats[i]; rep++, sliceIndex++) {
                int sBaseX = baseX + sx * sliceIndex;
                int sBaseY = baseY + sy * sliceIndex;
                int sBaseZ = baseZ + sz * sliceIndex;
                for (int r = 0; r < rows; r++) {
                    String row = slice.rows()[r];
                    int rBaseX = sBaseX + rx * r;
                    int rBaseY = sBaseY + ry * r;
                    int rBaseZ = sBaseZ + rz * r;
                    for (int c = 0; c < cols; c++) {
                        char symbol = row.charAt(c);
                        if (predicates.get(symbol).isAny()) {
                            continue;
                        }
                        consumer.accept(rBaseX + cx * c, rBaseY + cy * c, rBaseZ + cz * c, symbol);
                    }
                }
            }
        }
    }

    public List<PatternCell> patternCells(
            BlockPos controllerPos, Direction front, Direction up, Mirror mirror, int repeatSlices) {
        Direction sliceFacing = sliceDir.getFacing(front, up, mirror);
        Direction stringFacing = stringDir.getFacing(front, up, mirror);
        Direction charFacing = charDir.getFacing(front, up, mirror);
        int[] repeats = expandCounts(repeatSlices);
        List<PatternCell> result = new ArrayList<>();
        int sliceIndex = 0;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            for (int rep = 0; rep < repeats[i]; rep++, sliceIndex++) {
                for (int r = 0; r < rows; r++) {
                    String row = slice.rows()[r];
                    for (int c = 0; c < cols; c++) {
                        char symbol = row.charAt(c);
                        if (predicates.get(symbol).isAny()) {
                            continue;
                        }
                        BlockPos pos = cell(controllerPos, sliceFacing, stringFacing, charFacing, sliceIndex, r, c);
                        result.add(new PatternCell(pos, symbol, sliceIndex, r, c));
                    }
                }
            }
        }
        return result;
    }

    // 成型判定：命中即返回成型结果，否则返回差异最少的一组尝试
    public StructureResult match(
            Level level, BlockPos controllerPos, Direction front, Direction up, int maxRepeatSlices) {
        Attempt attempt = new Attempt();
        for (Mirror mirror : Mirror.values()) {
            StructureOrientation orientation = new StructureOrientation(front, up, mirror);
            expand(level, controllerPos, orientation, 0, 0, maxRepeatSlices, new int[slices.size()], attempt);
            if (attempt.formed != null) {
                return attempt.formed;
            }
        }
        return attempt.best != null ? attempt.best : StructureResult.EMPTY;
    }

    // 单次尝试的命中最多方块数，用于在多个镜像方案中挑选最接近成型的一组
    public int score(
            Level level, BlockPos controllerPos, Direction front, Direction up, Mirror mirror, int repeatSlices) {
        StructureOrientation orientation = new StructureOrientation(front, up, mirror);
        Direction sliceFacing = sliceDir.getFacing(front, up, mirror);
        Direction stringFacing = stringDir.getFacing(front, up, mirror);
        Direction charFacing = charDir.getFacing(front, up, mirror);
        int[] repeats = expandCounts(repeatSlices);
        int matched = 0;
        int sliceIndex = 0;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            for (int rep = 0; rep < repeats[i]; rep++, sliceIndex++) {
                for (int r = 0; r < rows; r++) {
                    String row = slice.rows()[r];
                    for (int c = 0; c < cols; c++) {
                        char symbol = row.charAt(c);
                        StructurePredicate predicate = predicates.get(symbol);
                        if (predicate.isAny()) {
                            continue;
                        }
                        BlockPos pos = cell(controllerPos, sliceFacing, stringFacing, charFacing, sliceIndex, r, c);
                        if (predicate.test(level, pos, level.getBlockState(pos), orientation) != null) {
                            matched++;
                        }
                    }
                }
            }
        }
        return matched;
    }

    private void expand(
            Level level,
            BlockPos controllerPos,
            StructureOrientation orientation,
            int index,
            int repeatSlices,
            int maxRepeatSlices,
            int[] repeats,
            Attempt attempt) {
        if (attempt.formed != null) {
            return;
        }
        if (index == slices.size()) {
            checkCombination(level, controllerPos, orientation, repeats, repeatSlices, attempt);
            return;
        }
        Slice slice = slices.get(index);
        int maxRepeats = slice.maxRepeats();
        if (slice.repeatable()) {
            int remainingMin = 0;
            for (int i = index + 1; i < slices.size(); i++) {
                Slice remaining = slices.get(i);
                if (remaining.repeatable()) {
                    remainingMin += remaining.minRepeats();
                }
            }
            maxRepeats = Math.min(maxRepeats, maxRepeatSlices - repeatSlices - remainingMin);
        }
        for (int rep = maxRepeats; rep >= slice.minRepeats(); rep--) {
            repeats[index] = rep;
            expand(
                    level,
                    controllerPos,
                    orientation,
                    index + 1,
                    repeatSlices + (slice.repeatable() ? rep : 0),
                    maxRepeatSlices,
                    repeats,
                    attempt);
            if (attempt.formed != null) {
                return;
            }
        }
    }

    private void checkCombination(
            Level level,
            BlockPos controllerPos,
            StructureOrientation orientation,
            int[] repeats,
            int repeatSlices,
            Attempt attempt) {
        int[] counts = new int[counted.size()];
        List<StructurePredicate> trail = new ArrayList<>(4);
        Direction sliceFacing = orientation.direction(sliceDir);
        Direction stringFacing = orientation.direction(stringDir);
        Direction charFacing = orientation.direction(charDir);
        List<BlockPos> cells = new ArrayList<>();
        List<ModuleInstance> modules = new ArrayList<>();
        int mismatches = 0;
        BlockPos firstPos = null;
        char firstExpected = ' ';
        Block firstFound = null;
        int sliceIndex = 0;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            for (int rep = 0; rep < repeats[i]; rep++, sliceIndex++) {
                for (int r = 0; r < rows; r++) {
                    String row = slice.rows()[r];
                    for (int c = 0; c < cols; c++) {
                        char symbol = row.charAt(c);
                        StructurePredicate predicate = predicates.get(symbol);
                        if (predicate.isAny()) {
                            continue;
                        }
                        BlockPos pos = cell(controllerPos, sliceFacing, stringFacing, charFacing, sliceIndex, r, c);
                        BlockState state = level.getBlockState(pos);
                        trail.clear();
                        StructurePredicate matched = predicate.match(level, pos, state, orientation, trail);
                        if (matched != null) {
                            boolean exceeded = false;
                            for (StructurePredicate node : trail) {
                                int idx = countIndex.get(node);
                                if (node.maxCount() >= 0 && ++counts[idx] > node.maxCount()) {
                                    exceeded = true;
                                } else if (node.maxCount() < 0) {
                                    counts[idx]++;
                                }
                            }
                            if (exceeded) {
                                matched = null;
                            } else {
                                matched.collectModules(pos, state, modules);
                            }
                        }
                        if (matched == null) {
                            mismatches++;
                            if (firstPos == null) {
                                firstPos = pos;
                                firstExpected = symbol;
                                firstFound = state.getBlock();
                            }
                            continue;
                        }
                        cells.add(pos);
                    }
                }
            }
        }
        for (int idx = 0; idx < counted.size(); idx++) {
            StructurePredicate node = counted.get(idx);
            if (node.minCount() > 0 && counts[idx] < node.minCount()) {
                mismatches++;
                if (firstPos == null) {
                    firstPos = controllerPos;
                    firstExpected = '?';
                }
            }
        }
        // 模块安装上限校验
        ModuleInstance conflict = ModuleSnapshot.firstConflict(modules);
        if (conflict != null) {
            mismatches++;
            if (firstPos == null) {
                firstPos = conflict.pos();
                firstExpected = '?';
                firstFound = level.getBlockState(conflict.pos()).getBlock();
            }
        }
        if (mismatches == 0) {
            attempt.formed = new StructureResult(
                    true,
                    repeatSlices,
                    orientation.mirror(),
                    0,
                    null,
                    ' ',
                    null,
                    List.copyOf(cells),
                    ModuleSnapshot.of(modules),
                    false);
        } else if (attempt.best == null || mismatches < attempt.best.mismatches()) {
            attempt.best = new StructureResult(
                    false,
                    0,
                    orientation.mirror(),
                    mismatches,
                    firstPos,
                    firstExpected,
                    firstFound,
                    List.of(),
                    ModuleSnapshot.EMPTY,
                    false);
        }
    }

    private int[] expandCounts(int repeatSlices) {
        int[] repeats = new int[slices.size()];
        int used = 0;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            repeats[i] = slice.minRepeats();
            if (slice.repeatable()) {
                used += repeats[i];
            }
        }
        for (int i = 0; i < slices.size() && used < repeatSlices; i++) {
            int extra = Math.min(slices.get(i).maxRepeats() - repeats[i], repeatSlices - used);
            repeats[i] += extra;
            used += extra;
        }
        return repeats;
    }

    private BlockPos cell(
            BlockPos controllerPos,
            Direction sliceFacing,
            Direction stringFacing,
            Direction charFacing,
            int sliceIndex,
            int row,
            int col) {
        int ds = sliceIndex - originSlice;
        int dr = row - originRow;
        int dc = col - originCol;
        return new BlockPos(
                controllerPos.getX()
                        + sliceFacing.getStepX() * ds
                        + stringFacing.getStepX() * dr
                        + charFacing.getStepX() * dc,
                controllerPos.getY()
                        + sliceFacing.getStepY() * ds
                        + stringFacing.getStepY() * dr
                        + charFacing.getStepY() * dc,
                controllerPos.getZ()
                        + sliceFacing.getStepZ() * ds
                        + stringFacing.getStepZ() * dr
                        + charFacing.getStepZ() * dc);
    }

    private static final class Attempt {

        @Nullable
        StructureResult formed;

        @Nullable
        StructureResult best;
    }

    public static final class Builder {

        private final RelativeDirection sliceDir;
        private final RelativeDirection stringDir;
        private final RelativeDirection charDir;
        private final List<Slice> slices = new ArrayList<>();
        private final Map<Character, StructurePredicate> predicates = new HashMap<>();
        private final Set<Character> usedChars = new HashSet<>();
        private int rows = -1;
        private int cols = -1;
        private int originSlice;
        private int originRow;
        private int originCol;

        private Builder(RelativeDirection sliceDir, RelativeDirection stringDir, RelativeDirection charDir) {
            this.sliceDir = sliceDir;
            this.stringDir = stringDir;
            this.charDir = charDir;
        }

        public Builder slice(String... rows) {
            return addSlice(1, 1, false, rows);
        }

        public Builder sliceRepeatable(int minRepeats, int maxRepeats, String... rows) {
            if (minRepeats < 1 || maxRepeats < minRepeats) {
                throw new IllegalArgumentException("Invalid repeat count: " + minRepeats + "~" + maxRepeats);
            }
            return addSlice(minRepeats, maxRepeats, true, rows);
        }

        private Builder addSlice(int minRepeats, int maxRepeats, boolean repeatable, String... rows) {
            validateRows(rows);
            for (String row : rows) {
                for (int i = 0; i < row.length(); i++) {
                    usedChars.add(row.charAt(i));
                }
            }
            slices.add(new Slice(rows.clone(), minRepeats, maxRepeats, repeatable));
            return this;
        }

        public Builder origin(int row, int col) {
            this.originRow = row;
            this.originCol = col;
            return this;
        }

        public Builder sliceOrigin(int sliceIndex) {
            this.originSlice = sliceIndex;
            return this;
        }

        public Builder where(char symbol, StructurePredicate predicate) {
            predicates.put(symbol, predicate);
            return this;
        }

        public MultiblockPattern build() {
            if (slices.isEmpty()) {
                throw new IllegalStateException("Structure pattern needs at least one slice");
            }
            if (originRow < 0 || originRow >= rows || originCol < 0 || originCol >= cols) {
                throw new IllegalStateException("Controller origin is outside the structure");
            }
            int minPhysicalSlices = 0;
            for (Slice slice : slices) {
                minPhysicalSlices += slice.minRepeats();
            }
            if (originSlice < 0 || originSlice >= minPhysicalSlices) {
                throw new IllegalStateException("Controller slice is outside the structure");
            }
            for (char symbol : usedChars) {
                if (!predicates.containsKey(symbol)) {
                    throw new IllegalStateException("Missing predicate for symbol '" + symbol + "'");
                }
            }
            int axes = 0;
            for (RelativeDirection dir : new RelativeDirection[] {sliceDir, stringDir, charDir}) {
                axes |= 1 << dir.axisIndex();
            }
            if (axes != 0b111) {
                throw new IllegalStateException("The three axes must each occupy a distinct direction");
            }
            List<StructurePredicate> counted = new ArrayList<>();
            for (StructurePredicate predicate : predicates.values()) {
                predicate.collectCounted(counted);
            }
            return new MultiblockPattern(
                    sliceDir,
                    stringDir,
                    charDir,
                    List.copyOf(slices),
                    Map.copyOf(predicates),
                    counted,
                    rows,
                    cols,
                    originSlice,
                    originRow,
                    originCol);
        }

        private void validateRows(String[] sliceRows) {
            if (sliceRows.length == 0 || sliceRows[0].isEmpty()) {
                throw new IllegalArgumentException("Structure slice must not be empty");
            }
            if (rows == -1) {
                rows = sliceRows.length;
                cols = sliceRows[0].length();
            }
            if (sliceRows.length != rows) {
                throw new IllegalArgumentException(
                        "Structure slice row count mismatch: expected " + rows + ", got " + sliceRows.length);
            }
            for (String row : sliceRows) {
                if (row.length() != cols) {
                    throw new IllegalArgumentException(
                            "Structure slice row width mismatch: expected " + cols + ", got " + row.length());
                }
            }
        }
    }
}
