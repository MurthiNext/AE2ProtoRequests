package com.murthinext.ae2pr.core.registry;

import appeng.core.definitions.AEBlocks;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * 母岩总表：档位与材质定位母岩，母岩定位自身能生长的晶簇等级。
 * 水晶反应器按权重抽取母岩，母岩催生器按晶簇表推进生长。
 * 内置表覆盖已知家族；未知母岩由催生器观察其自身生长补全，结果记入学习缓存。
 */
public final class BuddingTable {

    // 档位，顺序与反应器的档位权重一致
    public enum Tier {
        FLAWLESS,
        FLAWED,
        CHIPPED,
        DAMAGED
    }

    // 材质，幽匿母岩只参与生长表，不参与反应器抽取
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

    private static final TagKey<Block> FORGE_BUDDING = blockTag("forge", "budding");
    private static final TagKey<Block> COMMON_BUDDING = blockTag("c", "budding_blocks");
    private static final TagKey<Item> FORGE_BUDDING_ITEM = itemTag("forge", "budding");
    private static final TagKey<Item> COMMON_BUDDING_ITEM = itemTag("c", "budding_blocks");

    @Nullable
    private static Table table;

    // 学习缓存：内置表未收录的母岩靠观察自身生长补全，键为母岩方块
    private static final Map<Block, LearnedChain> LEARNED = new HashMap<>();

    private BuddingTable() {}

    // 抽取一块母岩：先定档位，再在该档位可用材质间挑选
    public static BlockState roll(RandomSource random) {
        Table current = table();
        int tier = pickTier(random);
        int total = 0;
        for (Material material : MATERIALS) {
            if (current.budding(material, tier) != null) {
                total += materialWeight(material);
            }
        }
        if (total <= 0) {
            return fallback(current);
        }
        int roll = random.nextInt(total);
        for (Material material : MATERIALS) {
            Block block = current.budding(material, tier);
            if (block == null) {
                continue;
            }
            roll -= materialWeight(material);
            if (roll < 0) {
                return block.defaultBlockState();
            }
        }
        return fallback(current);
    }

    // 母岩对应的晶簇等级：内置表优先，其次学习缓存，未学全时返回 null
    @Nullable
    public static Clusters clusters(Block budding) {
        Clusters builtin = table().clustersOf(budding);
        if (builtin != null) {
            return builtin;
        }
        LearnedChain learned = LEARNED.get(budding);
        return learned != null ? learned.clusters() : null;
    }

    public static boolean isBudding(BlockState state) {
        Block block = state.getBlock();
        if (table().clustersOf(block) != null || LEARNED.containsKey(block)) {
            return true;
        }
        if (state.is(FORGE_BUDDING) || state.is(COMMON_BUDDING)) {
            return true;
        }
        Item item = block.asItem();
        if (item == Items.AIR) {
            return false;
        }
        Holder<Item> holder = item.builtInRegistryHolder();
        return holder.is(FORGE_BUDDING_ITEM) || holder.is(COMMON_BUDDING_ITEM);
    }

    // 记录一次相邻面的生长结果，from 为空气或水表示母岩在空面长出第一级
    public static void observe(Block budding, BlockState from, BlockState to, Direction face) {
        if (!to.hasProperty(BlockStateProperties.FACING) || to.getValue(BlockStateProperties.FACING) != face) {
            return;
        }
        // 同一方块的状态变化不是晶簇升级
        if (from.getBlock() == to.getBlock()) {
            return;
        }
        if (from.isAir() || from.getFluidState().getType() == Fluids.WATER) {
            record(budding, null, to.getBlock());
            return;
        }
        if (!from.hasProperty(BlockStateProperties.FACING) || from.getValue(BlockStateProperties.FACING) != face) {
            return;
        }
        record(budding, from.getBlock(), to.getBlock());
    }

    public static void inherit(Block from, Block to) {
        LearnedChain chain = LEARNED.get(from);
        if (chain != null) {
            LEARNED.putIfAbsent(to, chain);
        }
    }

    private static void record(Block budding, @Nullable Block from, Block to) {
        LearnedChain chain = LEARNED.computeIfAbsent(budding, key -> new LearnedChain());
        Clusters learned = chain.record(from, to);
        if (learned == null) {
            return;
        }
        Log.LOGGER.info(
                "[BuddingAccelerator] learned {} -> {} -> {} -> {} for {}",
                id(learned.small()),
                id(learned.medium()),
                id(learned.large()),
                id(learned.cluster()),
                id(budding));
    }

    private static ResourceLocation id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static int pickTier(RandomSource random) {
        int total = 0;
        for (Tier tier : TIERS) {
            total += tierWeight(tier);
        }
        if (total <= 0) {
            return Tier.DAMAGED.ordinal();
        }
        int roll = random.nextInt(total);
        for (Tier tier : TIERS) {
            roll -= tierWeight(tier);
            if (roll < 0) {
                return tier.ordinal();
            }
        }
        return Tier.DAMAGED.ordinal();
    }

    // 全部权重为 0 时兜底无瑕赛特斯
    private static BlockState fallback(Table current) {
        Block block = current.budding(Material.CERTUS, Tier.FLAWLESS.ordinal());
        return block != null ? block.defaultBlockState() : Blocks.BUDDING_AMETHYST.defaultBlockState();
    }

    private static int tierWeight(Tier tier) {
        return switch (tier) {
            case FLAWLESS -> ExtraConfig.CRYSTAL_REACTOR_FLAWLESS_WEIGHT;
            case FLAWED -> ExtraConfig.CRYSTAL_REACTOR_FLAWED_WEIGHT;
            case CHIPPED -> ExtraConfig.CRYSTAL_REACTOR_CHIPPED_WEIGHT;
            case DAMAGED -> ExtraConfig.CRYSTAL_REACTOR_DAMAGED_WEIGHT;
        };
    }

    private static int materialWeight(Material material) {
        return switch (material) {
            case AMETHYST -> ExtraConfig.CRYSTAL_REACTOR_AMETHYST_WEIGHT;
            case CERTUS -> ExtraConfig.CRYSTAL_REACTOR_CERTUS_WEIGHT;
            case ENERGIZED -> ExtraConfig.CRYSTAL_REACTOR_ENERGIZED_WEIGHT;
            case OVERLOAD -> ExtraConfig.CRYSTAL_REACTOR_OVERLOAD_WEIGHT;
            case SCULK -> 0;
        };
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

    // 联动母岩按各自命名规律解析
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

    private static TagKey<Block> blockTag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static TagKey<Item> itemTag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static final class Table {

        private final Map<Material, Block[]> budding = new EnumMap<>(Material.class);
        private final Map<Block, Clusters> clusters = new HashMap<>();

        // 母岩按档位顺序给出，null 表示该档位缺失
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

    // 观察得到的晶簇链，四条边齐全后固化
    private static final class LearnedChain {

        @Nullable
        private Block small;

        private final Map<Block, Block> next = new HashMap<>();

        @Nullable
        private Clusters clusters;

        // 返回本次记录是否让链条首次补全
        @Nullable
        private Clusters record(@Nullable Block from, Block to) {
            if (from == null) {
                if (small == null) {
                    small = to;
                }
            } else {
                next.putIfAbsent(from, to);
            }
            if (clusters != null) {
                return null;
            }
            clusters = resolve();
            return clusters;
        }

        @Nullable
        private Clusters clusters() {
            return clusters;
        }

        @Nullable
        private Clusters resolve() {
            if (small == null) {
                return null;
            }
            Block medium = next.get(small);
            Block large = medium != null ? next.get(medium) : null;
            Block cluster = large != null ? next.get(large) : null;
            return cluster != null ? new Clusters(small, medium, large, cluster) : null;
        }
    }
}
