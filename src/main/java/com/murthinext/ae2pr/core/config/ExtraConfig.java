package com.murthinext.ae2pr.core.config;

import com.murthinext.ae2pr.api.math.LatexFormula;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeDefinition;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeDefinition;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;

// 硬编码的平衡性数值
public final class ExtraConfig {

    // 水晶装配线
    public static final int CRYSTAL_ASSEMBLY_LINE_PARALLEL_PER_REPEAT_SLICE = 8;
    public static final int CRYSTAL_ASSEMBLY_LINE_MAX_REPEAT_SLICES = 32;
    public static final int CRYSTAL_ASSEMBLY_LINE_MODULE_PARALLEL_BASE = 4;
    public static final double CRYSTAL_ASSEMBLY_LINE_MODULE_SPEED_BASE = 0.125;

    public static int crystalAssemblyLineParallelModuleBonus(int level) {
        return level <= 0 ? 0 : CRYSTAL_ASSEMBLY_LINE_MODULE_PARALLEL_BASE * level;
    }

    public static double crystalAssemblyLineSpeedModuleBonus(int level) {
        return level <= 0 ? 0.0 : CRYSTAL_ASSEMBLY_LINE_MODULE_SPEED_BASE * level;
    }

    // 名称压印工厂
    public static final double NAMING_FACTORY_MAX_POWER = 16000.0;
    public static final double NAMING_FACTORY_ENERGY_PER_ITEM = 250.0;

    // 地质勘探仪
    public static final double GEO_PROSPECTOR_MAX_POWER = 16000.0;
    public static final int GEO_PROSPECTOR_BASE_TICKS = 40;
    public static final double GEO_PROSPECTOR_BASE_ENERGY = 320.0;
    public static final double GEO_PROSPECTOR_ENRICHMENT_GAMMA = 2.2;
    public static final int GEO_PROSPECTOR_ENRICHMENT_MIN = 4;
    public static final int GEO_PROSPECTOR_ENRICHMENT_MAX = 32;
    public static final double GEO_PROSPECTOR_ORE_BREAK_CHANCE = 0.25;
    public static final int GEO_PROSPECTOR_RESCAN_INTERVAL_TICKS = 100;

    // 母岩催生器
    public static final double BUDDING_ACCELERATOR_POWER_PER_TICK = 8.0;
    public static final int BUDDING_ACCELERATOR_INTERVAL_TICKS = 20;
    public static final int BUDDING_ACCELERATOR_CHANCE_DENOMINATOR = 3;

    // ME算力控制器
    public static final double COMPUTATION_CONTROLLER_INTERNAL_MAX_POWER = 8000.0;
    public static final double COMPUTATION_CONTROLLER_IDLE_POWER_USAGE = 3.0;
    public static final int COMPUTATION_CONTROLLER_REQUIRED_ME_CHANNELS = 8;

    // 熔岩冶炼炉
    public static final double HIGH_REACTIVITY_LAVA_SMELTER_PASSIVE_ENERGY = 1000.0;
    public static final double HIGH_REACTIVITY_LAVA_SMELTER_DURABILITY_LOSS_CHANCE = 0.5;
    public static final int HIGH_REACTIVITY_LAVA_SMELTER_DURABILITY_PER_DUST = 32;
    public static final float HIGH_REACTIVITY_LAVA_SMELTER_POLLUTION_STRENGTH = 2.5F;

    // 压滤机
    public static final int FILTER_PRESS_PARALLEL_PER_REPEAT_SLICE = 8;

    // 能量核心并行倍率
    public static final double ENERGY_CORE_PARALLEL_MULTIPLIER_PER_TIER = 2.0;

    // 通式加工厂
    public static final int MULTI_FACTORY_INSCRIBING_DURATION = 100;
    public static final int MULTI_FACTORY_CHARGING_DURATION = 50;
    public static final double MULTI_FACTORY_INSCRIBING_ENERGY_PER_PARALLEL = 2000.0;
    public static final double MULTI_FACTORY_CHARGING_ENERGY_PER_PARALLEL = 1600.0;

    // 水晶反应器
    public static final int CRYSTAL_REACTOR_SOUNDS_PER_TICK = 2;
    public static final int CRYSTAL_REACTOR_RADIUS = 8;
    public static final int CRYSTAL_REACTOR_DEPTH = 4;
    public static final int CRYSTAL_REACTOR_DURATION_TICKS = 160;
    public static final int CRYSTAL_REACTOR_FLAWLESS_WEIGHT = 1;
    public static final int CRYSTAL_REACTOR_FLAWED_WEIGHT = 4;
    public static final int CRYSTAL_REACTOR_CHIPPED_WEIGHT = 8;
    public static final int CRYSTAL_REACTOR_DAMAGED_WEIGHT = 32;
    public static final int CRYSTAL_REACTOR_AMETHYST_WEIGHT = 1;
    public static final int CRYSTAL_REACTOR_CERTUS_WEIGHT = 1;
    public static final int CRYSTAL_REACTOR_ENERGIZED_WEIGHT = 1;
    public static final int CRYSTAL_REACTOR_OVERLOAD_WEIGHT = 1;

    // 穹顶破坏面板
    public static final double SKY_DOME_MIN_EFFICIENCY = 0.25;
    public static final double SKY_DOME_MAX_EFFICIENCY = 1.0;
    public static final int SKY_DOME_STANDARD_YIELD_PER_MINUTE = 256;

    // 升级卡
    public static final double LOSSY_SPEED_PER_CARD = 0.5;
    public static final double LOSSY_ENERGY_MULTIPLIER_PER_CARD = 4.0;
    public static final BaseUpgradeDefinition PAST_BASE =
            new BaseUpgradeDefinition("past_base_card", () -> 32, () -> 1.0, () -> 1.0);
    public static final FormulaUpgradeDefinition PAST_SPEED =
            formula("past_speed_card", FormulaUpgradeType.SPEED, "\\Delta a = 0.5");
    public static final FormulaUpgradeDefinition PAST_PARALLEL =
            formula("past_parallel_card", FormulaUpgradeType.PARALLEL, "\\Delta a = 64");
    public static final FormulaUpgradeDefinition PAST_ENERGY =
            formula("past_energy_card", FormulaUpgradeType.ENERGY, "\\Delta a = -0.05");
    public static final BaseUpgradeDefinition AEV_BASE =
            new BaseUpgradeDefinition("aev_base_card", () -> 64, () -> 2.0, () -> 1.0);
    public static final FormulaUpgradeDefinition AEV_SPEED = formula(
            "aev_speed_card",
            FormulaUpgradeType.SPEED,
            "\\Delta a = \\lceil \\sqrt{x_{base}}\\cdot\\log_2(x_{base}+1) \\rceil");
    public static final FormulaUpgradeDefinition AEV_PARALLEL = formula(
            "aev_parallel_card",
            FormulaUpgradeType.PARALLEL,
            "\\Delta a = \\lfloor x_{base}\\cdot\\log_2(x_{base}+1) \\rfloor");
    public static final FormulaUpgradeDefinition AEV_ENERGY =
            formula("aev_energy_card", FormulaUpgradeType.ENERGY, "\\Delta a = -\\frac{3}{20}x_{base}");

    // 爆炸
    public static final float AE_CELL_DETONATION_RADIUS = 2.0F;
    public static final float COLLAPSED_CELL_EXPLOSION_POWER = 6.0F;
    public static final float COLLAPSED_CELL_EXPLOSION_DAMAGE_RATIO = 0.5F;

    private ExtraConfig() {}

    private static FormulaUpgradeDefinition formula(String id, FormulaUpgradeType type, String source) {
        LatexFormula.parse(source);
        return new FormulaUpgradeDefinition(id, type, source, () -> source);
    }
}
