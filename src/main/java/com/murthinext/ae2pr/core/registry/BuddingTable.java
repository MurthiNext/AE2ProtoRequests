package com.murthinext.ae2pr.core.registry;

import appeng.core.definitions.AEBlocks;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * 母岩总表：只负责内置母岩家族的记录、查询与按外部权重抽取。
 */
public final class BuddingTable {

    public enum Tier {
        FLAWLESS,
        FLAWED,
        CHIPPED,
        DAMAGED
    }

    public enum Material {
        AMETHYST,
        CERTUS,
        ENERGIZED,
        OVERLOAD,
        SCULK
    }

    public record Clusters(Block small, Block medium, Block large, Block cluster) {}

    private static final Tier[] TIERS = Tier.values();
    private static final Material[] MATERIALS = Material.values();

    private static final String NEOECOAE = "neoecoae";
    private static final String AE2LT = "ae2lt";

    @Nullable
    private static Table table;

    private BuddingTable() {}

    // 按给定权重抽取母岩：先定档位，再在该档位可用材质间挑选；无可抽项时返回 null
    @Nullable
    public static Block roll(
            RandomSource random, ToIntFunction<Tier> tierWeight, ToIntFunction<Material> materialWeight) {
        Table current = table();
        int tier = pickTier(random, tierWeight).ordinal();
        int total = 0;
        for (Material material : MATERIALS) {
            if (current.budding(material, tier) != null) {
                total += materialWeight.applyAsInt(material);
            }
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (Material material : MATERIALS) {
            Block block = current.budding(material, tier);
            if (block == null) {
                continue;
            }
            roll -= materialWeight.applyAsInt(material);
            if (roll < 0) {
                return block;
            }
        }
        return null;
    }

    @Nullable
    public static Block budding(Material material, Tier tier) {
        return table().budding(material, tier.ordinal());
    }

    @Nullable
    public static Clusters clusters(Block budding) {
        return table().clustersOf(budding);
    }

    private static Tier pickTier(RandomSource random, ToIntFunction<Tier> tierWeight) {
        int total = 0;
        for (Tier tier : TIERS) {
            total += tierWeight.applyAsInt(tier);
        }
        if (total <= 0) {
            return Tier.DAMAGED;
        }
        int roll = random.nextInt(total);
        for (Tier tier : TIERS) {
            roll -= tierWeight.applyAsInt(tier);
            if (roll < 0) {
                return tier;
            }
        }
        return Tier.DAMAGED;
    }

    private static Table table() {
        Table cached = table;
        if (cached != null) {
            return cached;
        }
        Table built = new Table();
        built.add(
                Material.AMETHYST,
                new Clusters(
                        Blocks.SMALL_AMETHYST_BUD,
                        Blocks.MEDIUM_AMETHYST_BUD,
                        Blocks.LARGE_AMETHYST_BUD,
                        Blocks.AMETHYST_CLUSTER),
                Blocks.BUDDING_AMETHYST,
                null,
                null,
                null);
        built.add(
                Material.CERTUS,
                new Clusters(
                        AEBlocks.SMALL_QUARTZ_BUD.block(),
                        AEBlocks.MEDIUM_QUARTZ_BUD.block(),
                        AEBlocks.LARGE_QUARTZ_BUD.block(),
                        AEBlocks.QUARTZ_CLUSTER.block()),
                AEBlocks.FLAWLESS_BUDDING_QUARTZ.block(),
                AEBlocks.FLAWED_BUDDING_QUARTZ.block(),
                AEBlocks.CHIPPED_BUDDING_QUARTZ.block(),
                AEBlocks.DAMAGED_BUDDING_QUARTZ.block());
        built.add(
                Material.SCULK,
                new Clusters(
                        ModBlocks.SMALL_SCULK_CRYSTAL_BUD.get(),
                        ModBlocks.MEDIUM_SCULK_CRYSTAL_BUD.get(),
                        ModBlocks.LARGE_SCULK_CRYSTAL_BUD.get(),
                        ModBlocks.SCULK_CRYSTAL_CLUSTER.get()),
                ModBlocks.FLAWLESS_BUDDING_SCULK_CRYSTAL.get(),
                ModBlocks.FLAWED_BUDDING_SCULK_CRYSTAL.get(),
                ModBlocks.CHIPPED_BUDDING_SCULK_CRYSTAL.get(),
                ModBlocks.DAMAGED_BUDDING_SCULK_CRYSTAL.get());

        addModded(
                built,
                Material.ENERGIZED,
                NEOECOAE,
                new String[] {
                    "flawless_budding_energized_crystal",
                    "flawed_budding_energized_crystal",
                    "chipped_budding_energized_crystal",
                    "damaged_budding_energized_crystal"
                },
                new String[] {
                    "small_energized_crystal_bud",
                    "medium_energized_crystal_bud",
                    "large_energized_crystal_bud",
                    "energized_crystal_cluster"
                });
        addModded(
                built,
                Material.OVERLOAD,
                AE2LT,
                new String[] {
                    "flawless_budding_overload_crystal",
                    "flawed_budding_overload_crystal",
                    "cracked_budding_overload_crystal",
                    "damaged_budding_overload_crystal"
                },
                new String[] {
                    "small_overload_crystal_bud",
                    "medium_overload_crystal_bud",
                    "large_overload_crystal_bud",
                    "overload_crystal_cluster"
                });

        table = built;
        return built;
    }

    private static void addModded(
            Table built, Material material, String namespace, String[] buddingIds, String[] clusterIds) {
        Block[] clusters = new Block[clusterIds.length];
        for (int index = 0; index < clusterIds.length; index++) {
            clusters[index] = block(namespace, clusterIds[index]);
            if (clusters[index] == null) {
                return;
            }
        }
        Block[] budding = new Block[buddingIds.length];
        for (int index = 0; index < buddingIds.length; index++) {
            budding[index] = block(namespace, buddingIds[index]);
        }
        built.add(material, new Clusters(clusters[0], clusters[1], clusters[2], clusters[3]), budding);
    }

    @Nullable
    private static Block block(String namespace, String path) {
        return BuiltInRegistries.BLOCK
                .getOptional(ResourceLocation.fromNamespaceAndPath(namespace, path))
                .orElse(null);
    }

    private static final class Table {

        private final Map<Material, Block[]> budding = new EnumMap<>(Material.class);
        private final Map<Block, Clusters> clusters = new HashMap<>();

        private void add(Material material, Clusters family, Block... blocks) {
            Block[] slots = new Block[TIERS.length];
            for (int tier = 0; tier < TIERS.length && tier < blocks.length; tier++) {
                Block block = blocks[tier];
                slots[tier] = block;
                if (block != null) {
                    clusters.put(block, family);
                }
            }
            budding.put(material, slots);
        }

        @Nullable
        private Block budding(Material material, int tier) {
            Block[] slots = budding.get(material);
            return slots == null ? null : slots[tier];
        }

        @Nullable
        private Clusters clustersOf(Block block) {
            return clusters.get(block);
        }
    }
}
