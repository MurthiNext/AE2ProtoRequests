package com.murthinext.ae2pr.api.mining;

import com.murthinext.ae2pr.api.Ids;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import org.jetbrains.annotations.Nullable;

public enum MiningStratum {
    SOIL("soil", 0.01D, 0.03D),
    STONE("stone", 0.005D, 0.08D),
    DEEP_STONE("deep_stone", 0.0025D, 0.12D),
    METEORITE("meteorite", 0.002D, 0.15D);

    public static final TagKey<Block> ALL_STRATA = BlockTags.create(Ids.of("miner_strata"));
    public static final TagKey<Block> UNBREAKABLE = BlockTags.create(Ids.of("miner_unbreakable"));
    public static final TagKey<Block> POOL_BLACKLIST = BlockTags.create(Ids.of("miner_pool_blacklist"));
    public static final TagKey<Block> COMMON_ORES =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "ores"));

    // 判定优先级：更具体的特殊岩层优先于宽泛的 STONE 标签（例如深板岩同时属于 base_stone_overworld）
    private static final MiningStratum[] MATCH_ORDER = {METEORITE, DEEP_STONE, SOIL, STONE};

    private final String id;
    private final TagKey<Block> tag;
    private final double breakChance;
    private final double oreChance;

    MiningStratum(String id, double breakChance, double oreChance) {
        this.id = id;
        this.tag = BlockTags.create(Ids.of("miner_strata/" + id));
        this.breakChance = breakChance;
        this.oreChance = oreChance;
    }

    public String id() {
        return id;
    }

    public TagKey<Block> tag() {
        return tag;
    }

    public double breakChance() {
        return breakChance;
    }

    public double oreChance() {
        return oreChance;
    }

    public String translationKey() {
        return "ae2pr.mining.stratum." + id;
    }

    public static boolean isOreBlock(BlockState state) {
        return state.is(Tags.Blocks.ORES) || state.is(COMMON_ORES);
    }

    @Nullable
    public static MiningStratum match(BlockState state) {
        for (MiningStratum stratum : MATCH_ORDER) {
            if (state.is(stratum.tag)) {
                return stratum;
            }
        }
        return null;
    }

    @Nullable
    public static MiningStratum byId(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (MiningStratum stratum : values()) {
            if (stratum.id.equals(normalized)) {
                return stratum;
            }
        }
        return null;
    }
}
