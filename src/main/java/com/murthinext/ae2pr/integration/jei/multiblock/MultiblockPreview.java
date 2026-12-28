package com.murthinext.ae2pr.integration.jei.multiblock;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.multiblock.Mirror;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.MultiblockPreviewLayout;
import com.murthinext.ae2pr.api.multiblock.StructureFacadeStyle;
import com.murthinext.ae2pr.api.multiblock.StructureOrientation;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleProvider;
import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.block.feature.filter_press.FilterPressPlateBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.client.render.scene.SceneBlockAccess;
import com.murthinext.ae2pr.device.energy_cell.AECellBlock;
import com.murthinext.ae2pr.integration.jei.scene.VirtualWorld;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

// 只读预览世界：使用紧凑空间网格、按层索引与增量替换校验
public final class MultiblockPreview implements VirtualWorld {

    private static final StructureOrientation ORIENTATION =
            new StructureOrientation(Direction.NORTH, Direction.UP, Mirror.NONE);
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int MAX_DENSE_VOLUME = 4_194_304;
    private static final int[] EMPTY_INTS = new int[0];

    public record Cell(BlockPos pos, StructurePredicate predicate, List<Block> candidates) {}

    private record PredicateInfo(
            List<Block> candidates,
            Set<Block> candidateSet,
            List<StructurePredicate> leaves,
            List<Set<Block>> leafBlockSets) {

        @Nullable
        StructurePredicate matchLeaf(Block block) {
            for (int i = 0; i < leaves.size(); i++) {
                if (leafBlockSets.get(i).contains(block)) {
                    return leaves.get(i);
                }
            }
            return null;
        }
    }

    private final Block controller;
    private final MultiblockPattern pattern;

    @Nullable
    private final StructureFacadeStyle facade;

    private final LevelLightEngine lightEngine;
    private final Map<StructurePredicate, PredicateInfo> predicateInfo = new IdentityHashMap<>();
    private final Map<StructurePredicate, Set<Block>> leafBlocks = new IdentityHashMap<>();
    private final Set<StructurePredicate> trackedLeaves = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<StructurePredicate, Integer> leafCounts = new IdentityHashMap<>();
    private final Int2ObjectOpenHashMap<ModuleInstance> activeModules = new Int2ObjectOpenHashMap<>();
    private final Map<ModuleType, int[]> uniformModuleCells = new HashMap<>();
    private final Map<Block, Integer> blockCounts = new LinkedHashMap<>();

    private Cell[] cellArray = new Cell[0];
    private int[] cellXs = EMPTY_INTS;
    private int[] cellYs = EMPTY_INTS;
    private int[] cellZs = EMPTY_INTS;
    private int[] layerStart = {0};
    private List<Cell> cells = List.of();
    private List<BlockPos> positions = List.of();
    private List<ItemStack> materials = List.of();
    private AABB bounds = new AABB(BlockPos.ZERO);

    private int minX;
    private int minY;
    private int minZ;
    private int sizeX = 1;
    private int sizeY = 1;
    private int sizeZ = 1;
    private int strideY = 1;
    private int strideZ = 1;
    private boolean dense;

    @Nullable
    private BlockState[] stateGrid;

    @Nullable
    private int[] cellIndexGrid;

    @Nullable
    private Long2ObjectOpenHashMap<BlockState> sparseStates;

    @Nullable
    private Long2IntOpenHashMap sparseCellIndices;

    private int unsatisfiedMinCount;
    private int exceededMaxCount;
    private boolean hasFilterPlates;
    private boolean hasFluids;
    private boolean formed;
    private int repeatSlices;
    private int layer = -1;
    private long revision;

    public MultiblockPreview(
            Block controller,
            MultiblockPattern pattern,
            @Nullable StructureFacadeStyle facade,
            LevelLightEngine lightEngine) {
        this.controller = controller;
        this.pattern = pattern;
        this.facade = facade;
        this.lightEngine = lightEngine;
        setRepeatSlices(pattern.minRepeatSlices());
    }

    public void setRepeatSlices(int repeatSlices) {
        this.repeatSlices = Mth.clamp(repeatSlices, pattern.minRepeatSlices(), pattern.maxRepeatSlices());
        Long2ObjectOpenHashMap<Block> previousBlocks = capturePreviousBlocks();

        IntArrayList rawX = new IntArrayList();
        IntArrayList rawY = new IntArrayList();
        IntArrayList rawZ = new IntArrayList();
        List<StructurePredicate> rawPredicates = new ArrayList<>();
        int[] minMax = {
            Integer.MAX_VALUE,
            Integer.MAX_VALUE,
            Integer.MAX_VALUE,
            Integer.MIN_VALUE,
            Integer.MIN_VALUE,
            Integer.MIN_VALUE
        };

        pattern.forEachCell(
                BlockPos.ZERO, Direction.NORTH, Direction.UP, Mirror.NONE, this.repeatSlices, (x, y, z, symbol) -> {
                    StructurePredicate predicate = pattern.predicate(symbol);
                    PredicateInfo info = infoFor(predicate);
                    if (info.candidates().isEmpty()) {
                        return;
                    }
                    rawX.add(x);
                    rawY.add(y);
                    rawZ.add(z);
                    rawPredicates.add(predicate);
                    if (x < minMax[0]) {
                        minMax[0] = x;
                    }
                    if (y < minMax[1]) {
                        minMax[1] = y;
                    }
                    if (z < minMax[2]) {
                        minMax[2] = z;
                    }
                    if (x > minMax[3]) {
                        minMax[3] = x;
                    }
                    if (y > minMax[4]) {
                        minMax[4] = y;
                    }
                    if (z > minMax[5]) {
                        minMax[5] = z;
                    }
                });

        int count = rawPredicates.size();
        if (count == 0) {
            clearStructure();
            revision++;
            return;
        }

        minX = minMax[0];
        minY = minMax[1];
        minZ = minMax[2];
        sizeX = minMax[3] - minX + 1;
        sizeY = minMax[4] - minY + 1;
        sizeZ = minMax[5] - minZ + 1;
        strideZ = sizeX;
        strideY = sizeX * sizeZ;
        bounds = new AABB(minX, minY, minZ, minMax[3] + 1, minMax[4] + 1, minMax[5] + 1);

        // 按 Y 坐标计数排序，保证按层连续布局与单层 O(单层数) 遍历
        int[] countsPerY = new int[sizeY];
        for (int i = 0; i < count; i++) {
            countsPerY[rawY.getInt(i) - minY]++;
        }
        int[] starts = new int[sizeY + 1];
        for (int y = 0; y < sizeY; y++) {
            starts[y + 1] = starts[y] + countsPerY[y];
        }
        int[] writeCursor = starts.clone();

        Cell[] sortedCells = new Cell[count];
        int[] sortedX = new int[count];
        int[] sortedY = new int[count];
        int[] sortedZ = new int[count];
        for (int i = 0; i < count; i++) {
            int x = rawX.getInt(i);
            int y = rawY.getInt(i);
            int z = rawZ.getInt(i);
            int dst = writeCursor[y - minY]++;
            StructurePredicate predicate = rawPredicates.get(i);
            PredicateInfo info = predicateInfo.get(predicate);
            sortedX[dst] = x;
            sortedY[dst] = y;
            sortedZ[dst] = z;
            sortedCells[dst] = new Cell(new BlockPos(x, y, z), predicate, info.candidates());
        }

        cellArray = sortedCells;
        cellXs = sortedX;
        cellYs = sortedY;
        cellZs = sortedZ;
        layerStart = starts;
        cells = List.of(sortedCells);
        positions = new PositionList(sortedCells);

        long volume = (long) sizeX * (long) sizeY * (long) sizeZ;
        dense = volume > 0 && volume <= MAX_DENSE_VOLUME && volume <= Math.max(262_144L, (long) count * 8L);
        if (dense) {
            stateGrid = new BlockState[(int) volume];
            cellIndexGrid = new int[(int) volume];
            Arrays.fill(cellIndexGrid, -1);
            sparseStates = null;
            sparseCellIndices = null;
        } else {
            stateGrid = null;
            cellIndexGrid = null;
            sparseStates = new Long2ObjectOpenHashMap<>(count);
            sparseCellIndices = new Long2IntOpenHashMap(count);
            sparseCellIndices.defaultReturnValue(-1);
        }

        double centerX = bounds.getCenter().x;
        double centerZ = bounds.getCenter().z;
        for (int i = 0; i < count; i++) {
            Cell cell = cellArray[i];
            int x = cellXs[i];
            int y = cellYs[i];
            int z = cellZs[i];
            PredicateInfo info = predicateInfo.get(cell.predicate());
            Block previous = previousBlocks == null ? null : previousBlocks.get(BlockPos.asLong(x, y, z));
            Block block = previous != null && info.candidateSet().contains(previous)
                    ? previous
                    : info.candidates().get(0);
            BlockState state = stateFor(x, y, z, centerX, centerZ, cell.predicate(), block);
            putCellStorage(i, x, y, z, state);
        }

        rebuildIndexesAndStats();
        applyShapes();
        this.layer = Mth.clamp(this.layer, -1, getHeight() - 1);
        rebuildMaterials();
        revision++;
    }

    private void clearStructure() {
        cellArray = new Cell[0];
        cellXs = EMPTY_INTS;
        cellYs = EMPTY_INTS;
        cellZs = EMPTY_INTS;
        layerStart = new int[] {0};
        cells = List.of();
        positions = List.of();
        materials = List.of();
        bounds = new AABB(BlockPos.ZERO);
        minX = 0;
        minY = 0;
        minZ = 0;
        sizeX = 1;
        sizeY = 1;
        sizeZ = 1;
        strideY = 1;
        strideZ = 1;
        dense = false;
        stateGrid = null;
        cellIndexGrid = null;
        sparseStates = null;
        sparseCellIndices = null;
        leafCounts.clear();
        activeModules.clear();
        uniformModuleCells.clear();
        blockCounts.clear();
        unsatisfiedMinCount = 0;
        exceededMaxCount = 0;
        hasFilterPlates = false;
        hasFluids = false;
        layer = -1;
    }

    @Nullable
    private Long2ObjectOpenHashMap<Block> capturePreviousBlocks() {
        int count = cellArray.length;
        if (count == 0) {
            return null;
        }
        Long2ObjectOpenHashMap<Block> previous = new Long2ObjectOpenHashMap<>(count);
        for (int i = 0; i < count; i++) {
            BlockState state = rawStateAt(cellXs[i], cellYs[i], cellZs[i]);
            if (state != null) {
                previous.put(BlockPos.asLong(cellXs[i], cellYs[i], cellZs[i]), state.getBlock());
            }
        }
        return previous;
    }

    private PredicateInfo infoFor(StructurePredicate predicate) {
        PredicateInfo existing = predicateInfo.get(predicate);
        if (existing != null) {
            return existing;
        }
        List<Block> blocks = MultiblockPreviewLayout.previewCandidates(predicate);
        Set<Block> blockSet = new HashSet<>(blocks);
        List<StructurePredicate> leaves = predicate.leaves();
        List<Set<Block>> leafSets = new ArrayList<>(leaves.size());
        for (StructurePredicate leaf : leaves) {
            trackedLeaves.add(leaf);
            Set<Block> set = leafBlocks.computeIfAbsent(leaf, key -> new HashSet<>(key.previewBlocks()));
            leafSets.add(set);
        }
        PredicateInfo info = new PredicateInfo(blocks, blockSet, leaves, leafSets);
        predicateInfo.put(predicate, info);
        return info;
    }

    private void rebuildIndexesAndStats() {
        leafCounts.clear();
        activeModules.clear();
        uniformModuleCells.clear();
        blockCounts.clear();
        hasFilterPlates = false;
        hasFluids = false;

        Map<ModuleType, IntArrayList> uniformBuckets = new HashMap<>();
        Set<ModuleType> uniformTypes = new HashSet<>();
        for (PredicateInfo info : predicateInfo.values()) {
            for (Block candidate : info.candidates()) {
                if (candidate instanceof ModuleProvider provider) {
                    ModuleType type = provider.moduleDefinition().type();
                    if (type.uniform()) {
                        uniformTypes.add(type);
                    }
                }
            }
        }

        for (int i = 0; i < cellArray.length; i++) {
            Cell cell = cellArray[i];
            BlockState state = rawStateAt(cellXs[i], cellYs[i], cellZs[i]);
            if (state == null) {
                continue;
            }
            Block block = state.getBlock();
            if (block instanceof FilterPressPlateBlock) {
                hasFilterPlates = true;
            }
            if (!state.getFluidState().isEmpty()) {
                hasFluids = true;
            }
            if (block.asItem() != Items.AIR) {
                blockCounts.merge(block, 1, Integer::sum);
            }
            PredicateInfo info = predicateInfo.get(cell.predicate());
            StructurePredicate matchedLeaf = info.matchLeaf(block);
            if (matchedLeaf != null) {
                leafCounts.merge(matchedLeaf, 1, Integer::sum);
            }
            if (block instanceof ModuleProvider provider) {
                activeModules.put(i, new ModuleInstance(cell.pos(), block, provider.moduleDefinition()));
            }
            for (ModuleType type : uniformTypes) {
                if (cell.predicate().acceptsModule(type)) {
                    uniformBuckets
                            .computeIfAbsent(type, ignored -> new IntArrayList())
                            .add(i);
                }
            }
        }

        for (Map.Entry<ModuleType, IntArrayList> entry : uniformBuckets.entrySet()) {
            uniformModuleCells.put(entry.getKey(), entry.getValue().toIntArray());
        }

        unsatisfiedMinCount = 0;
        exceededMaxCount = 0;
        for (StructurePredicate leaf : trackedLeaves) {
            int count = leafCounts.getOrDefault(leaf, 0);
            if (count < leaf.minCount()) {
                unsatisfiedMinCount++;
            }
            if (leaf.maxCount() >= 0 && count > leaf.maxCount()) {
                exceededMaxCount++;
            }
        }
    }

    // 按最终排布补一次连接状态，让滤板等方块在预览里也显示成正确的外形
    private void applyShapes() {
        if (!hasFilterPlates) {
            return;
        }
        FullStateView view = new FullStateView();
        for (int i = 0; i < cellArray.length; i++) {
            int x = cellXs[i];
            int y = cellYs[i];
            int z = cellZs[i];
            BlockState current = rawStateAt(x, y, z);
            if (current == null || !(current.getBlock() instanceof FilterPressPlateBlock)) {
                continue;
            }
            BlockState refined = FilterPressPlateBlock.connectedShape(current, view, cellArray[i].pos());
            if (refined != current) {
                setStateAt(x, y, z, refined);
            }
        }
    }

    public List<Cell> cells() {
        return cells;
    }

    @Override
    public List<BlockPos> positions() {
        return positions;
    }

    public int repeatSlices() {
        return repeatSlices;
    }

    @Override
    public AABB bounds() {
        return bounds;
    }

    public AABB visibleBounds() {
        if (layer < 0) {
            return bounds;
        }
        int targetY = minY + layer;
        return new AABB(bounds.minX, targetY, bounds.minZ, bounds.maxX, targetY + 1, bounds.maxZ);
    }

    public Block controller() {
        return controller;
    }

    public boolean supportsFormed() {
        return facade != null;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean showsFormedEffects() {
        return formed && layer < 0;
    }

    public void setFormed(boolean formed) {
        boolean target = facade != null && formed;
        if (this.formed == target) {
            return;
        }
        this.formed = target;
        refreshFormedStates();
        revision++;
    }

    public int layer() {
        return layer;
    }

    public void setLayer(int layer) {
        int clamped = Mth.clamp(layer, -1, getHeight() - 1);
        if (clamped != this.layer) {
            boolean hadEffects = showsFormedEffects();
            this.layer = clamped;
            if (hadEffects != showsFormedEffects()) {
                refreshFormedStates();
            }
            revision++;
        }
    }

    private void refreshFormedStates() {
        for (int i = 0; i < cellArray.length; i++) {
            int x = cellXs[i];
            int y = cellYs[i];
            int z = cellZs[i];
            BlockState current = rawStateAt(x, y, z);
            if (current != null) {
                BlockState updated = applyFormed(current);
                if (updated != current) {
                    setStateAt(x, y, z, updated);
                }
            }
        }
    }

    @Override
    public long revision() {
        return revision;
    }

    @Override
    public boolean isVisible(BlockPos pos) {
        return isVisible(pos.getX(), pos.getY(), pos.getZ());
    }

    public boolean isVisible(int x, int y, int z) {
        if (layer >= 0 && y != minY + layer) {
            return false;
        }
        return rawStateAt(x, y, z) != null;
    }

    @Nullable
    public Cell cellAt(int x, int y, int z) {
        int index = cellIndexAt(x, y, z);
        return index >= 0 ? cellArray[index] : null;
    }

    public List<ItemStack> materials() {
        return materials;
    }

    public boolean canReplace(Cell selected, Block block) {
        PredicateInfo selectedInfo = predicateInfo.get(selected.predicate());
        if (selectedInfo == null || !selectedInfo.candidateSet().contains(block)) {
            return false;
        }
        int selectedIndex = cellIndexAt(
                selected.pos().getX(), selected.pos().getY(), selected.pos().getZ());
        if (selectedIndex < 0) {
            return false;
        }
        ModuleType uniformType = uniformModuleType(selected, block);
        int[] affected;
        if (uniformType != null) {
            affected = uniformModuleCells.getOrDefault(uniformType, EMPTY_INTS);
            for (int index : affected) {
                PredicateInfo info = predicateInfo.get(cellArray[index].predicate());
                if (info == null || !info.candidateSet().contains(block)) {
                    return false;
                }
            }
        } else {
            affected = new int[] {selectedIndex};
        }

        Map<StructurePredicate, Integer> leafDeltas = null;
        boolean moduleChanged = false;
        for (int index : affected) {
            Cell cell = cellArray[index];
            BlockState oldState = rawStateAt(cellXs[index], cellYs[index], cellZs[index]);
            if (oldState == null) {
                continue;
            }
            Block oldBlock = oldState.getBlock();
            if (oldBlock == block) {
                continue;
            }
            if (oldBlock instanceof ModuleProvider || block instanceof ModuleProvider) {
                moduleChanged = true;
            }
            PredicateInfo info = predicateInfo.get(cell.predicate());
            StructurePredicate oldLeaf = info.matchLeaf(oldBlock);
            StructurePredicate newLeaf = info.matchLeaf(block);
            if (oldLeaf != newLeaf) {
                if (leafDeltas == null) {
                    leafDeltas = new IdentityHashMap<>(4);
                }
                if (oldLeaf != null) {
                    leafDeltas.merge(oldLeaf, -1, Integer::sum);
                }
                if (newLeaf != null) {
                    leafDeltas.merge(newLeaf, 1, Integer::sum);
                }
            }
        }

        int unsatisfiedDelta = 0;
        int exceededDelta = 0;
        if (leafDeltas != null) {
            for (Map.Entry<StructurePredicate, Integer> entry : leafDeltas.entrySet()) {
                int delta = entry.getValue();
                if (delta == 0) {
                    continue;
                }
                StructurePredicate leaf = entry.getKey();
                int oldCount = leafCounts.getOrDefault(leaf, 0);
                int newCount = oldCount + delta;
                if (leaf.maxCount() >= 0 && newCount > leaf.maxCount()) {
                    return false;
                }
                boolean wasUnsatisfied = oldCount < leaf.minCount();
                boolean nowUnsatisfied = newCount < leaf.minCount();
                if (wasUnsatisfied && !nowUnsatisfied) {
                    unsatisfiedDelta--;
                } else if (!wasUnsatisfied && nowUnsatisfied) {
                    unsatisfiedDelta++;
                }
                if (leaf.maxCount() >= 0) {
                    boolean wasExceeded = oldCount > leaf.maxCount();
                    boolean nowExceeded = newCount > leaf.maxCount();
                    if (wasExceeded && !nowExceeded) {
                        exceededDelta--;
                    } else if (!wasExceeded && nowExceeded) {
                        exceededDelta++;
                    }
                }
            }
        }
        if (unsatisfiedMinCount + unsatisfiedDelta > 0 || exceededMaxCount + exceededDelta > 0) {
            return false;
        }
        if (!moduleChanged && activeModules.isEmpty()) {
            return true;
        }
        List<ModuleInstance> modules = new ArrayList<>(activeModules.size() + affected.length);
        if (affected.length == 1) {
            int target = affected[0];
            for (Int2ObjectOpenHashMap.Entry<ModuleInstance> entry : activeModules.int2ObjectEntrySet()) {
                if (entry.getIntKey() != target) {
                    modules.add(entry.getValue());
                }
            }
            if (block instanceof ModuleProvider provider) {
                modules.add(new ModuleInstance(cellArray[target].pos(), block, provider.moduleDefinition()));
            }
        } else {
            Int2ObjectOpenHashMap<ModuleInstance> simulated = new Int2ObjectOpenHashMap<>(activeModules);
            for (int index : affected) {
                if (block instanceof ModuleProvider provider) {
                    simulated.put(
                            index, new ModuleInstance(cellArray[index].pos(), block, provider.moduleDefinition()));
                } else {
                    simulated.remove(index);
                }
            }
            modules.addAll(simulated.values());
        }
        return ModuleSnapshot.firstConflict(modules) == null;
    }

    public void replace(Cell selected, Block block) {
        if (!canReplace(selected, block)) {
            return;
        }
        int selectedIndex = cellIndexAt(
                selected.pos().getX(), selected.pos().getY(), selected.pos().getZ());
        if (selectedIndex < 0) {
            return;
        }
        double centerX = bounds.getCenter().x;
        double centerZ = bounds.getCenter().z;
        ModuleType uniformType = uniformModuleType(selected, block);
        boolean changed = false;
        if (uniformType != null) {
            for (int index : uniformModuleCells.getOrDefault(uniformType, EMPTY_INTS)) {
                changed |= applySingleReplacement(index, block, centerX, centerZ);
            }
        } else {
            changed = applySingleReplacement(selectedIndex, block, centerX, centerZ);
        }
        if (!changed) {
            return;
        }
        applyShapes();
        rebuildMaterials();
        revision++;
    }

    private boolean applySingleReplacement(int index, Block block, double centerX, double centerZ) {
        Cell cell = cellArray[index];
        int x = cellXs[index];
        int y = cellYs[index];
        int z = cellZs[index];
        BlockState oldState = rawStateAt(x, y, z);
        if (oldState == null || oldState.getBlock() == block) {
            return false;
        }
        Block oldBlock = oldState.getBlock();
        BlockState newState = stateFor(x, y, z, centerX, centerZ, cell.predicate(), block);
        setStateAt(x, y, z, newState);
        if (block instanceof FilterPressPlateBlock) {
            hasFilterPlates = true;
        }
        if (!newState.getFluidState().isEmpty()) {
            hasFluids = true;
        }
        if (oldBlock.asItem() != Items.AIR) {
            decrementBlockCount(oldBlock);
        }
        if (block.asItem() != Items.AIR) {
            blockCounts.merge(block, 1, Integer::sum);
        }
        PredicateInfo info = predicateInfo.get(cell.predicate());
        StructurePredicate oldLeaf = info.matchLeaf(oldBlock);
        StructurePredicate newLeaf = info.matchLeaf(block);
        if (oldLeaf != newLeaf) {
            if (oldLeaf != null) {
                adjustLeafCount(oldLeaf, -1);
            }
            if (newLeaf != null) {
                adjustLeafCount(newLeaf, 1);
            }
        }
        if (block instanceof ModuleProvider provider) {
            activeModules.put(index, new ModuleInstance(cell.pos(), block, provider.moduleDefinition()));
        } else {
            activeModules.remove(index);
        }
        return true;
    }

    private void decrementBlockCount(Block block) {
        Integer count = blockCounts.get(block);
        if (count == null || count <= 1) {
            blockCounts.remove(block);
        } else {
            blockCounts.put(block, count - 1);
        }
    }

    private void adjustLeafCount(StructurePredicate leaf, int delta) {
        int oldCount = leafCounts.getOrDefault(leaf, 0);
        int newCount = oldCount + delta;
        if (newCount <= 0) {
            leafCounts.remove(leaf);
        } else {
            leafCounts.put(leaf, newCount);
        }
        boolean wasUnsatisfied = oldCount < leaf.minCount();
        boolean nowUnsatisfied = newCount < leaf.minCount();
        if (wasUnsatisfied && !nowUnsatisfied) {
            unsatisfiedMinCount--;
        } else if (!wasUnsatisfied && nowUnsatisfied) {
            unsatisfiedMinCount++;
        }
        if (leaf.maxCount() >= 0) {
            boolean wasExceeded = oldCount > leaf.maxCount();
            boolean nowExceeded = newCount > leaf.maxCount();
            if (wasExceeded && !nowExceeded) {
                exceededMaxCount--;
            } else if (!wasExceeded && nowExceeded) {
                exceededMaxCount++;
            }
        }
    }

    @Nullable
    private static ModuleType uniformModuleType(Cell selected, Block block) {
        if (block instanceof ModuleProvider provider) {
            ModuleType type = provider.moduleDefinition().type();
            if (type.uniform() && selected.predicate().acceptsModule(type)) {
                return type;
            }
        }
        return null;
    }

    // 把玩家替换过的方块恢复为默认方块
    public void resetBlocks() {
        if (cellArray.length == 0) {
            return;
        }
        double centerX = bounds.getCenter().x;
        double centerZ = bounds.getCenter().z;
        for (int i = 0; i < cellArray.length; i++) {
            Cell cell = cellArray[i];
            Block defaultBlock = cell.candidates().get(0);
            BlockState state =
                    stateFor(cellXs[i], cellYs[i], cellZs[i], centerX, centerZ, cell.predicate(), defaultBlock);
            setStateAt(cellXs[i], cellYs[i], cellZs[i], state);
        }
        rebuildIndexesAndStats();
        applyShapes();
        rebuildMaterials();
        revision++;
    }

    private BlockState stateFor(
            int x, int y, int z, double centerX, double centerZ, StructurePredicate predicate, Block block) {
        BlockState state = MultiblockPreviewLayout.stateFor(
                x, y, z, 0, 0, 0, centerX, centerZ, predicate, block, Direction.NORTH, ORIENTATION);
        return applyFormed(state);
    }

    private BlockState applyFormed(BlockState state) {
        if (facade == null) {
            return state;
        }
        Block block = state.getBlock();
        if (block instanceof MultiblockControllerBlock<?>) {
            return state.setValue(MultiblockControllerBlock.FORMED, formed);
        }
        if (block instanceof FormedActiveBlock) {
            return state.setValue(FormedActiveBlock.FORMED, formed).setValue(FormedActiveBlock.ACTIVE, false);
        }
        if (MachinePartBlock.isPart(state)) {
            int style = formed ? facade.style() : MachinePartBlock.DEFAULT_STYLE;
            return state.setValue(MachinePartBlock.FORMED, formed).setValue(MachinePartBlock.STYLE, style);
        }
        if (block instanceof EnergyCoreBlock) {
            return state.setValue(EnergyCoreBlock.PHASE_HIDDEN, showsFormedEffects() && hidesEnergyCores());
        }
        if (block instanceof AECellBlock) {
            return state.setValue(AECellBlock.HIDDEN, showsFormedEffects() && hidesEnergyCells());
        }
        return state;
    }

    private boolean hidesEnergyCores() {
        FormedPreviewRenderer renderer = FormedPreviewRenderer.of(controller);
        return renderer != null && renderer.hidesEnergyCores();
    }

    private boolean hidesEnergyCells() {
        FormedPreviewRenderer renderer = FormedPreviewRenderer.of(controller);
        return renderer != null && renderer.hidesEnergyCells();
    }

    private void rebuildMaterials() {
        List<ItemStack> result = new ArrayList<>(blockCounts.size());
        BlockState controller = rawStateAt(0, 0, 0);
        Block controllerBlock =
                controller != null && controller.getBlock().asItem() != Items.AIR ? controller.getBlock() : null;
        if (controllerBlock != null) {
            Integer count = blockCounts.get(controllerBlock);
            if (count != null && count > 0) {
                result.add(new ItemStack(controllerBlock, count));
            }
        }
        for (Map.Entry<Block, Integer> entry : blockCounts.entrySet()) {
            if (entry.getKey() == controllerBlock || entry.getValue() <= 0) {
                continue;
            }
            result.add(new ItemStack(entry.getKey(), entry.getValue()));
        }
        materials = List.copyOf(result);
    }

    private void putCellStorage(int index, int x, int y, int z, BlockState state) {
        if (dense) {
            int gridIndex = gridIndex(x, y, z);
            stateGrid[gridIndex] = state;
            cellIndexGrid[gridIndex] = index;
        } else {
            long key = BlockPos.asLong(x, y, z);
            sparseStates.put(key, state);
            sparseCellIndices.put(key, index);
        }
    }

    private void setStateAt(int x, int y, int z, BlockState state) {
        if (dense) {
            stateGrid[gridIndex(x, y, z)] = state;
        } else {
            sparseStates.put(BlockPos.asLong(x, y, z), state);
        }
    }

    @Nullable
    private BlockState rawStateAt(int x, int y, int z) {
        if (dense) {
            int lx = x - minX;
            int ly = y - minY;
            int lz = z - minZ;
            if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= sizeY || lz >= sizeZ) {
                return null;
            }
            return stateGrid[ly * strideY + lz * strideZ + lx];
        }
        return sparseStates == null ? null : sparseStates.get(BlockPos.asLong(x, y, z));
    }

    private int cellIndexAt(int x, int y, int z) {
        if (dense) {
            int lx = x - minX;
            int ly = y - minY;
            int lz = z - minZ;
            if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= sizeY || lz >= sizeZ) {
                return -1;
            }
            return cellIndexGrid[ly * strideY + lz * strideZ + lx];
        }
        return sparseCellIndices == null ? -1 : sparseCellIndices.get(BlockPos.asLong(x, y, z));
    }

    private int gridIndex(int x, int y, int z) {
        return (y - minY) * strideY + (z - minZ) * strideZ + (x - minX);
    }

    @Override
    public int visibleBlockCount() {
        if (cellArray.length == 0) {
            return 0;
        }
        if (layer < 0) {
            return cellArray.length;
        }
        return layerStart[layer + 1] - layerStart[layer];
    }

    @Override
    public void forEachVisibleBlock(BlockVisitor visitor) {
        if (cellArray.length == 0) {
            return;
        }
        int start = layer < 0 ? 0 : layerStart[layer];
        int end = layer < 0 ? cellArray.length : layerStart[layer + 1];
        for (int i = start; i < end; i++) {
            int x = cellXs[i];
            int y = cellYs[i];
            int z = cellZs[i];
            BlockState state = rawStateAt(x, y, z);
            if (state != null && !visitor.visit(x, y, z, state)) {
                return;
            }
        }
    }

    @Override
    public boolean isPreviewWorld() {
        return true;
    }

    @Override
    public boolean isLayerSliced() {
        return layer >= 0;
    }

    @Override
    public boolean hasFluidBlocks() {
        return hasFluids;
    }

    @Override
    public SceneBlockAccess createRenderSnapshot() {
        int visible = visibleBlockCount();
        int start = layer < 0 ? 0 : layerStart[layer];
        int end = layer < 0 ? cellArray.length : layerStart[layer + 1];
        int targetY = layer < 0 ? Integer.MIN_VALUE : minY + layer;
        if (dense) {
            return new DenseRenderSnapshot(
                    stateGrid.clone(),
                    cellXs,
                    cellYs,
                    cellZs,
                    start,
                    end,
                    visible,
                    minX,
                    minY,
                    minZ,
                    sizeX,
                    sizeY,
                    sizeZ,
                    strideY,
                    strideZ,
                    targetY,
                    hasFluids,
                    lightEngine);
        }
        Long2ObjectOpenHashMap<BlockState> cloned =
                sparseStates == null ? new Long2ObjectOpenHashMap<>(0) : new Long2ObjectOpenHashMap<>(sparseStates);
        return new SparseRenderSnapshot(
                cloned, cellXs, cellYs, cellZs, start, end, visible, minY, sizeY, targetY, hasFluids, lightEngine);
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return getBlockState(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public BlockState getBlockState(int x, int y, int z) {
        if (layer >= 0 && y != minY + layer) {
            return AIR;
        }
        BlockState state = rawStateAt(x, y, z);
        return state == null ? AIR : state;
    }

    @Override
    public BlockState getStructureBlockState(BlockPos pos) {
        BlockState state = rawStateAt(pos.getX(), pos.getY(), pos.getZ());
        return state == null ? AIR : state;
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getHeight() {
        return sizeY;
    }

    @Override
    public int getMinBuildHeight() {
        return minY;
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return shadeFor(direction, shade);
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return lightEngine;
    }

    @Override
    public int getBrightness(LightLayer lightLayer, BlockPos pos) {
        return 15;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int skyDarken) {
        return 15;
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        return 0xFFFFFF;
    }

    private static float shadeFor(Direction direction, boolean shade) {
        if (!shade) {
            return 1.0F;
        }
        return switch (direction) {
            case DOWN -> 0.5F;
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
        };
    }

    private static final class PositionList extends AbstractList<BlockPos> {

        private final Cell[] cells;

        private PositionList(Cell[] cells) {
            this.cells = cells;
        }

        @Override
        public BlockPos get(int index) {
            return cells[index].pos();
        }

        @Override
        public int size() {
            return cells.length;
        }
    }

    private final class FullStateView implements BlockGetter {

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState state = rawStateAt(pos.getX(), pos.getY(), pos.getZ());
            return state == null ? AIR : state;
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return sizeY;
        }

        @Override
        public int getMinBuildHeight() {
            return minY;
        }
    }

    // 冻结后的不可变稠密快照，供后台线程无锁烘焙
    private static final class DenseRenderSnapshot implements SceneBlockAccess {

        private final BlockState[] grid;
        private final int[] xs;
        private final int[] ys;
        private final int[] zs;
        private final int start;
        private final int end;
        private final int visibleCount;
        private final int minX;
        private final int minY;
        private final int minZ;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final int strideY;
        private final int strideZ;
        private final int targetY;
        private final boolean hasFluids;
        private final LevelLightEngine lightEngine;

        private DenseRenderSnapshot(
                BlockState[] grid,
                int[] xs,
                int[] ys,
                int[] zs,
                int start,
                int end,
                int visibleCount,
                int minX,
                int minY,
                int minZ,
                int sizeX,
                int sizeY,
                int sizeZ,
                int strideY,
                int strideZ,
                int targetY,
                boolean hasFluids,
                LevelLightEngine lightEngine) {
            this.grid = grid;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            this.start = start;
            this.end = end;
            this.visibleCount = visibleCount;
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            this.strideY = strideY;
            this.strideZ = strideZ;
            this.targetY = targetY;
            this.hasFluids = hasFluids;
            this.lightEngine = lightEngine;
        }

        @Override
        public int visibleBlockCount() {
            return visibleCount;
        }

        @Override
        public void forEachVisibleBlock(BlockVisitor visitor) {
            for (int i = start; i < end; i++) {
                int x = xs[i];
                int y = ys[i];
                int z = zs[i];
                BlockState state = grid[(y - minY) * strideY + (z - minZ) * strideZ + (x - minX)];
                if (state != null && !visitor.visit(x, y, z, state)) {
                    return;
                }
            }
        }

        @Override
        public BlockState getBlockState(int x, int y, int z) {
            if (targetY != Integer.MIN_VALUE && y != targetY) {
                return AIR;
            }
            int lx = x - minX;
            int ly = y - minY;
            int lz = z - minZ;
            if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= sizeY || lz >= sizeZ) {
                return AIR;
            }
            BlockState state = grid[ly * strideY + lz * strideZ + lx];
            return state == null ? AIR : state;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return getBlockState(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public BlockState getStructureBlockState(BlockPos pos) {
            int lx = pos.getX() - minX;
            int ly = pos.getY() - minY;
            int lz = pos.getZ() - minZ;
            if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= sizeY || lz >= sizeZ) {
                return AIR;
            }
            BlockState state = grid[ly * strideY + lz * strideZ + lx];
            return state == null ? AIR : state;
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return sizeY;
        }

        @Override
        public int getMinBuildHeight() {
            return minY;
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return shadeFor(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return lightEngine;
        }

        @Override
        public int getBrightness(LightLayer lightLayer, BlockPos pos) {
            return 15;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int skyDarken) {
            return 15;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return 0xFFFFFF;
        }

        @Override
        public boolean isPreviewWorld() {
            return true;
        }

        @Override
        public boolean isLayerSliced() {
            return targetY != Integer.MIN_VALUE;
        }

        @Override
        public boolean hasFluidBlocks() {
            return hasFluids;
        }
    }

    private static final class SparseRenderSnapshot implements SceneBlockAccess {

        private final Long2ObjectOpenHashMap<BlockState> states;
        private final int[] xs;
        private final int[] ys;
        private final int[] zs;
        private final int start;
        private final int end;
        private final int visibleCount;
        private final int minY;
        private final int sizeY;
        private final int targetY;
        private final boolean hasFluids;
        private final LevelLightEngine lightEngine;

        private SparseRenderSnapshot(
                Long2ObjectOpenHashMap<BlockState> states,
                int[] xs,
                int[] ys,
                int[] zs,
                int start,
                int end,
                int visibleCount,
                int minY,
                int sizeY,
                int targetY,
                boolean hasFluids,
                LevelLightEngine lightEngine) {
            this.states = states;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            this.start = start;
            this.end = end;
            this.visibleCount = visibleCount;
            this.minY = minY;
            this.sizeY = sizeY;
            this.targetY = targetY;
            this.hasFluids = hasFluids;
            this.lightEngine = lightEngine;
        }

        @Override
        public int visibleBlockCount() {
            return visibleCount;
        }

        @Override
        public void forEachVisibleBlock(BlockVisitor visitor) {
            for (int i = start; i < end; i++) {
                int x = xs[i];
                int y = ys[i];
                int z = zs[i];
                BlockState state = states.get(BlockPos.asLong(x, y, z));
                if (state != null && !visitor.visit(x, y, z, state)) {
                    return;
                }
            }
        }

        @Override
        public BlockState getBlockState(int x, int y, int z) {
            if (targetY != Integer.MIN_VALUE && y != targetY) {
                return AIR;
            }
            BlockState state = states.get(BlockPos.asLong(x, y, z));
            return state == null ? AIR : state;
        }

        @Override
        public BlockState getStructureBlockState(BlockPos pos) {
            BlockState state = states.get(pos.asLong());
            return state == null ? AIR : state;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return getBlockState(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return sizeY;
        }

        @Override
        public int getMinBuildHeight() {
            return minY;
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return shadeFor(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return lightEngine;
        }

        @Override
        public int getBrightness(LightLayer lightLayer, BlockPos pos) {
            return 15;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int skyDarken) {
            return 15;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return 0xFFFFFF;
        }

        @Override
        public boolean isPreviewWorld() {
            return true;
        }

        @Override
        public boolean isLayerSliced() {
            return targetY != Integer.MIN_VALUE;
        }

        @Override
        public boolean hasFluidBlocks() {
            return hasFluids;
        }
    }
}
