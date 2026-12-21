package com.murthinext.ae2pr.core.config;

// 硬编码的平衡性数值
public final class ExtraConfig {

    // 水晶装配线
    public static final int CRYSTAL_ASSEMBLY_LINE_BASE_PARALLEL = 16;
    public static final int CRYSTAL_ASSEMBLY_LINE_PARALLEL_PER_REPEAT_SLICE = 8;
    public static final int CRYSTAL_ASSEMBLY_LINE_MAX_REPEAT_SLICES = 32;
    public static final int CRYSTAL_ASSEMBLY_LINE_MODULE_PARALLEL_PER_UNIT = 16;
    public static final double CRYSTAL_ASSEMBLY_LINE_MODULE_SPEED_PER_UNIT = 0.5;

    // 名称压印工厂
    public static final double NAMING_FACTORY_MAX_POWER = 16000.0;
    public static final double NAMING_FACTORY_ENERGY_PER_ITEM = 250.0;

    // 母岩催生器
    public static final double BUDDING_ACCELERATOR_POWER_PER_TICK = 8.0;
    public static final int BUDDING_ACCELERATOR_INTERVAL_TICKS = 20;
    public static final int BUDDING_ACCELERATOR_CHANCE_DENOMINATOR = 3;

    // ME算力控制器
    public static final double COMPUTATION_CONTROLLER_INTERNAL_MAX_POWER = 8000.0;
    public static final double COMPUTATION_CONTROLLER_IDLE_POWER_USAGE = 3.0;
    public static final int COMPUTATION_CONTROLLER_REQUIRED_ME_CHANNELS = 8;

    // 熔岩冶炼炉
    public static final int HIGH_REACTIVITY_LAVA_SMELTER_BASE_PARALLEL = 64;
    public static final double HIGH_REACTIVITY_LAVA_SMELTER_PASSIVE_ENERGY = 1000.0;
    public static final double HIGH_REACTIVITY_LAVA_SMELTER_DURABILITY_LOSS_CHANCE = 0.5;
    public static final int HIGH_REACTIVITY_LAVA_SMELTER_MAX_DURABILITY = 128;
    public static final int HIGH_REACTIVITY_LAVA_SMELTER_DURABILITY_PER_DUST = 32;

    // 物质相变仪
    public static final int MATTER_PHASE_TRANSFORMER_BASE_PARALLEL = 64;

    // 水晶反应仓
    public static final int CRYSTAL_REACTION_CHAMBER_BASE_PARALLEL = 64;

    // 晶能工作站
    public static final int CRYSTAL_WORKSTATION_BASE_PARALLEL = 64;

    // 跳汰机
    public static final int JIG_BASE_PARALLEL = 64;

    // 压滤机
    public static final int FILTER_PRESS_BASE_PARALLEL = 64;
    public static final int FILTER_PRESS_PARALLEL_PER_REPEAT_SLICE = 8;

    // 通式加工厂
    public static final int MULTI_FACTORY_BASE_PARALLEL = 64;
    public static final int MULTI_FACTORY_INSCRIBING_DURATION = 100;
    public static final int MULTI_FACTORY_CHARGING_DURATION = 50;
    public static final double MULTI_FACTORY_INSCRIBING_ENERGY_PER_PARALLEL = 2000.0;
    public static final double MULTI_FACTORY_CHARGING_ENERGY_PER_PARALLEL = 1600.0;

    // 集成式质量发生器
    public static final int INTEGRATED_MASS_FABRICATOR_BASE_PARALLEL = 64;

    // 物质精炼池
    public static final int MATTER_REFINING_POOL_BASE_PARALLEL = 64;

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

    private ExtraConfig() {}
}
