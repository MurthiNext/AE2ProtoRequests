package com.murthinext.ae2pr.api.multiblock.module;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

public final class ModuleSnapshot {

    public static final ModuleSnapshot EMPTY = new ModuleSnapshot(List.of());

    public record Conflict(
            Kind kind,
            ModuleType type,
            int actual,
            int limit,
            List<BlockPos> positions,
            @Nullable Block firstBlock,
            @Nullable Block conflictBlock) {

        public enum Kind {
            TOO_MANY,
            MIXED_TYPES
        }
    }

    private final List<ModuleInstance> modules;
    private final Map<ModuleType, Integer> counts = new HashMap<>();
    private final Map<ModuleType, Integer> levels = new HashMap<>();

    private ModuleSnapshot(List<ModuleInstance> modules) {
        this.modules = modules;
        for (ModuleInstance module : modules) {
            ModuleDefinition definition = module.definition();
            counts.merge(definition.type(), 1, Integer::sum);
            levels.merge(definition.type(), definition.level(), Math::max);
        }
    }

    public static ModuleSnapshot of(List<ModuleInstance> modules) {
        return modules.isEmpty() ? EMPTY : new ModuleSnapshot(List.copyOf(modules));
    }

    public List<ModuleInstance> modules() {
        return modules;
    }

    public int count(ModuleType type) {
        return counts.getOrDefault(type, 0);
    }

    public int level(ModuleType type) {
        return levels.getOrDefault(type, 0);
    }

    public boolean satisfies(List<ModuleRequirement> requirements) {
        for (ModuleRequirement requirement : requirements) {
            if (level(requirement.type()) < requirement.minLevel()) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    public static ModuleInstance firstConflict(List<ModuleInstance> modules) {
        Map<ModuleType, Integer> seen = new HashMap<>();
        Map<ModuleType, Block> uniformBlocks = new HashMap<>();
        for (ModuleInstance module : modules) {
            ModuleType type = module.definition().type();
            int count = seen.merge(type, 1, Integer::sum);
            if (type.maxCount() >= 0 && count > type.maxCount()) {
                return module;
            }
            if (type.uniform()) {
                Block first = uniformBlocks.putIfAbsent(type, module.block());
                if (first != null && first != module.block()) {
                    return module;
                }
            }
        }
        return null;
    }

    public static List<Conflict> findConflicts(List<ModuleInstance> modules) {
        if (modules.isEmpty()) {
            return List.of();
        }
        Map<ModuleType, List<ModuleInstance>> grouped = new LinkedHashMap<>();
        for (ModuleInstance module : modules) {
            grouped.computeIfAbsent(module.definition().type(), ignored -> new ArrayList<>())
                    .add(module);
        }
        List<Conflict> conflicts = new ArrayList<>();
        for (Map.Entry<ModuleType, List<ModuleInstance>> entry : grouped.entrySet()) {
            ModuleType type = entry.getKey();
            List<ModuleInstance> instances = entry.getValue();
            if (type.maxCount() >= 0 && instances.size() > type.maxCount()) {
                List<BlockPos> positions = new ArrayList<>(instances.size());
                for (ModuleInstance instance : instances) {
                    positions.add(instance.pos());
                }
                conflicts.add(new Conflict(
                        Conflict.Kind.TOO_MANY,
                        type,
                        instances.size(),
                        type.maxCount(),
                        List.copyOf(positions),
                        instances.get(0).block(),
                        null));
            }
            if (type.uniform() && instances.size() > 1) {
                Map<Block, Integer> blockCounts = new LinkedHashMap<>();
                for (ModuleInstance instance : instances) {
                    blockCounts.merge(instance.block(), 1, Integer::sum);
                }
                if (blockCounts.size() > 1) {
                    Block majority = null;
                    int majorityCount = -1;
                    for (Map.Entry<Block, Integer> countEntry : blockCounts.entrySet()) {
                        if (countEntry.getValue() > majorityCount) {
                            majorityCount = countEntry.getValue();
                            majority = countEntry.getKey();
                        }
                    }
                    List<BlockPos> conflictingPositions = new ArrayList<>();
                    Block conflictBlock = null;
                    for (ModuleInstance instance : instances) {
                        if (instance.block() != majority) {
                            conflictingPositions.add(instance.pos());
                            if (conflictBlock == null) {
                                conflictBlock = instance.block();
                            }
                        }
                    }
                    conflicts.add(new Conflict(
                            Conflict.Kind.MIXED_TYPES,
                            type,
                            instances.size(),
                            1,
                            List.copyOf(conflictingPositions),
                            majority,
                            conflictBlock));
                }
            }
        }
        return conflicts.isEmpty() ? List.of() : List.copyOf(conflicts);
    }
}
