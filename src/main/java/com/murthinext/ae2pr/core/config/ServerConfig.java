package com.murthinext.ae2pr.core.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.EnergyAmount;
import com.murthinext.ae2pr.api.math.LatexFormula;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeDefinition;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeDefinition;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.core.network.ServerConfigSyncPacket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class ServerConfig {
    public static final String FILE_NAME = "ae2pr-server.toml";

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.IntValue MAX_ROUNDS;
    private static final ForgeConfigSpec.IntValue RETRY_COUNT;
    private static final ForgeConfigSpec.IntValue RETRY_INTERVAL_TICKS;

    private static final ForgeConfigSpec.IntValue REQUESTER_SLOTS;
    private static final ForgeConfigSpec.DoubleValue REQUESTER_IDLE_ENERGY;
    private static final ForgeConfigSpec.BooleanValue REQUESTER_REQUIRE_CHANNEL;

    private static final ForgeConfigSpec.BooleanValue ASSEMBLY_ITEMS_ORDERED;
    private static final ForgeConfigSpec.BooleanValue ASSEMBLY_FLUIDS_ORDERED;

    private static final ForgeConfigSpec.DoubleValue SKY_DOME_MIN_EFFICIENCY;
    private static final ForgeConfigSpec.DoubleValue SKY_DOME_MAX_EFFICIENCY;
    private static final ForgeConfigSpec.IntValue SKY_DOME_STANDARD_YIELD;

    private static final ForgeConfigSpec.BooleanValue SHRIEKER_REQUIRES_CAN_SUMMON;
    private static final ForgeConfigSpec.DoubleValue ECHO_LISTENER_RADIUS_MULTIPLIER;

    private static final ForgeConfigSpec.DoubleValue LOSSY_SPEED_PER_CARD;
    private static final ForgeConfigSpec.DoubleValue LOSSY_ENERGY_MULTIPLIER_PER_CARD;

    private static final ForgeConfigSpec.BooleanValue COLLAPSE_ENABLED;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> COLLAPSE_EXTRA_BLOCKS;
    private static final ForgeConfigSpec.LongValue COLLAPSE_THRESHOLD;

    public static final BaseUpgradeDefinition AEV_BASE;
    public static final FormulaUpgradeDefinition AEV_SPEED;
    public static final FormulaUpgradeDefinition AEV_PARALLEL;
    public static final FormulaUpgradeDefinition AEV_ENERGY;

    public static final ForgeConfigSpec SPEC;

    private static final AtomicBoolean FALLBACK_WARNED = new AtomicBoolean();

    static {
        BUILDER.push("repeatOrder");
        MAX_ROUNDS =
                BUILDER.comment("单次重复下单允许的最大轮数").defineInRange("maxRounds", Integer.MAX_VALUE, 1, Integer.MAX_VALUE);
        RETRY_COUNT = BUILDER.comment("开始下一轮失败后的重试次数").defineInRange("retryCount", 3, 0, 100);
        RETRY_INTERVAL_TICKS = BUILDER.comment("相邻两次重试之间的间隔（ticks）").defineInRange("retryIntervalTicks", 20, 1, 72000);
        BUILDER.pop();

        BUILDER.push("redstoneRequester");
        REQUESTER_SLOTS = BUILDER.comment("ME 红石请求器可标记的物品数量").defineInRange("slots", 5, 1, 63);
        REQUESTER_IDLE_ENERGY =
                BUILDER.comment("ME 红石请求器空闲时从网络抽取的能量（AE）").defineInRange("idleEnergy", 5.0, 0.0, EnergyAmount.MAX);
        REQUESTER_REQUIRE_CHANNEL = BUILDER.comment("ME 红石请求器是否需要占用一个网络频道").define("requireChannel", true);
        BUILDER.pop();

        BUILDER.push("machine");
        BUILDER.push("crystalAssemblyLine");
        ASSEMBLY_ITEMS_ORDERED = BUILDER.comment("水晶装配线物品输入是否有序").define("itemInputsOrdered", true);
        ASSEMBLY_FLUIDS_ORDERED = BUILDER.comment("水晶装配线流体输入是否有序").define("fluidInputsOrdered", false);
        BUILDER.pop();

        BUILDER.push("skyDomeAnnihilationPlane");
        SKY_DOME_MIN_EFFICIENCY = BUILDER.comment("穹顶破坏面板的最低效率（%）").defineInRange("minEfficiency", 25.0, 0.0, 100.0);
        SKY_DOME_MAX_EFFICIENCY = BUILDER.comment("穹顶破坏面板的最高效率（%）").defineInRange("maxEfficiency", 100.0, 0.0, 100.0);
        SKY_DOME_STANDARD_YIELD =
                BUILDER.comment("穹顶破坏面板的标准陨石粉产出量").defineInRange("standardYieldPerMinute", 256, 0, 1_000_000);
        BUILDER.pop();
        BUILDER.pop();

        BUILDER.push("sculk");
        SHRIEKER_REQUIRES_CAN_SUMMON = BUILDER.comment("通过幽匿尖啸体升级有瑕幽匿水晶母岩时，是否要求尖啸体自身能够生成坚守者（can_summon）")
                .define("shriekerRequiresCanSummon", false);
        ECHO_LISTENER_RADIUS_MULTIPLIER = BUILDER.comment("回声效果下幽匿感测体等振动监听范围的倍率，上限受振动事件派发半径限制")
                .defineInRange("echoListenerRadiusMultiplier", 1.75, 1.0, 2.0);
        BUILDER.pop();

        BUILDER.push("upgrades");
        LOSSY_SPEED_PER_CARD =
                BUILDER.comment("多方块机器每张加速卡提供的速度加成，加法叠加").defineInRange("lossySpeedPerCard", 0.5, 0.0, 100.0);
        LOSSY_ENERGY_MULTIPLIER_PER_CARD = BUILDER.comment("多方块机器每张加速卡对单次作业耗能的倍率，逐张相乘")
                .defineInRange("lossyEnergyMultiplierPerCard", 4.0, 1.0, 1000.0);
        AEV_BASE = defineBase("aev_base_card", 64, 2.0, 1.0, "AEV 基准数值卡");
        AEV_SPEED = define(
                "aev_speed_card",
                FormulaUpgradeType.SPEED,
                "f(x)=\\lceil \\sqrt{x}\\cdot\\log_2(x+1) \\rceil",
                "AEV 速度升级卡（基于有效速度基准 x 提供增量）");
        AEV_PARALLEL = define(
                "aev_parallel_card",
                FormulaUpgradeType.PARALLEL,
                "f(x)=\\lfloor x\\cdot\\log_2(x+1) \\rfloor",
                "AEV 并行升级卡（基于有效并行基准 x 提供增量）");
        AEV_ENERGY = define(
                "aev_energy_card", FormulaUpgradeType.ENERGY, "f(x)=\\frac{3}{20}x", "AEV 节能升级卡（基于有效耗能基准 x 提供减免）");
        BUILDER.pop();

        BUILDER.push("collapse");
        COLLAPSE_ENABLED = BUILDER.comment("是否允许机器被破坏时把超量内容压成坍缩物品存储元件", "开启后默认兼容本模组仓室与 AE 系列（接口、样板供应器等使用 AE2 通用库存的机器）")
                .define("enableCollapse", true);
        COLLAPSE_EXTRA_BLOCKS = BUILDER.comment(
                        "额外允许坍缩的方块，格式为 modid:itemid 或 modid:*", "为这些方块读取 Forge 物品能力中的内容；modid:* 表示该模组全部方块")
                .defineListAllowEmpty(
                        "extraEnableCollapse", List.of(), entry -> entry instanceof String text && !text.isBlank());
        COLLAPSE_THRESHOLD = BUILDER.comment("触发坍缩的物品数量阈值").defineInRange("threshold", 32768L, 1L, Long.MAX_VALUE);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private ServerConfig() {}

    // 客户端在进入服务器前还未收到同步配置，此时回退到默认值
    private static <T> T read(ForgeConfigSpec.ConfigValue<T> value) {
        if (SPEC.isLoaded()) {
            return value.get();
        }
        if (FALLBACK_WARNED.compareAndSet(false, true)) {
            ae2pr.LOGGER.warn("Server config not loaded yet, falling back to defaults");
        }
        return value.getDefault();
    }

    // 服务端已运行时的配置重载不会由 Forge 重发，这里补一次全量同步
    public static void onReload(ModConfigEvent.Reloading event) {
        var config = event.getConfig();
        var server = ServerLifecycleHooks.getCurrentServer();
        if (config.getSpec() == SPEC && config.getConfigData() instanceof CommentedFileConfig && server != null) {
            byte[] snapshot = TomlFormat.instance()
                    .createWriter()
                    .writeToString(config.getConfigData())
                    .getBytes(StandardCharsets.UTF_8);
            server.execute(
                    () -> ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new ServerConfigSyncPacket(snapshot)));
        }
    }

    private static BaseUpgradeDefinition defineBase(
            String id, int parallelBase, double speedBase, double energyBase, String meaning) {
        BUILDER.comment(meaning).push(id);
        ForgeConfigSpec.IntValue parallel =
                BUILDER.comment("基础并行数值").defineInRange("parallelBase", parallelBase, 1, Integer.MAX_VALUE);
        ForgeConfigSpec.DoubleValue speed =
                BUILDER.comment("基础速度倍率").defineInRange("speedBase", speedBase, 1.0, Integer.MAX_VALUE);
        ForgeConfigSpec.DoubleValue energy =
                BUILDER.comment("基础耗能倍率").defineInRange("energyBase", energyBase, 0.0, 1000.0);
        BUILDER.pop();
        return new BaseUpgradeDefinition(id, () -> read(parallel), () -> read(speed), () -> read(energy));
    }

    private static FormulaUpgradeDefinition define(
            String id, FormulaUpgradeType type, String fallback, String meaning) {
        LatexFormula.parse(fallback);
        BUILDER.push(id);
        ForgeConfigSpec.ConfigValue<String> value = BUILDER.comment(meaning).define("formula", fallback, candidate -> {
            if (!(candidate instanceof String source)) {
                return false;
            }
            try {
                LatexFormula.parse(source);
                return true;
            } catch (IllegalArgumentException exception) {
                ae2pr.LOGGER.warn("Invalid upgrade formula for {}: {}", id, exception.getMessage());
                return false;
            }
        });
        BUILDER.pop();
        return new FormulaUpgradeDefinition(id, type, fallback, () -> read(value));
    }

    public static int maxRounds() {
        return read(MAX_ROUNDS);
    }

    public static int retryCount() {
        return read(RETRY_COUNT);
    }

    public static int retryIntervalTicks() {
        return read(RETRY_INTERVAL_TICKS);
    }

    public static int requesterSlots() {
        return read(REQUESTER_SLOTS);
    }

    public static double requesterIdleEnergy() {
        return read(REQUESTER_IDLE_ENERGY);
    }

    public static boolean requesterRequireChannel() {
        return read(REQUESTER_REQUIRE_CHANNEL);
    }

    public static boolean assemblyItemsOrdered() {
        return read(ASSEMBLY_ITEMS_ORDERED);
    }

    public static boolean assemblyFluidsOrdered() {
        return read(ASSEMBLY_FLUIDS_ORDERED);
    }

    public static double skyDomeMinEfficiency() {
        return read(SKY_DOME_MIN_EFFICIENCY) / 100.0;
    }

    public static double skyDomeMaxEfficiency() {
        return read(SKY_DOME_MAX_EFFICIENCY) / 100.0;
    }

    public static int skyDomeStandardYieldPerMinute() {
        return read(SKY_DOME_STANDARD_YIELD);
    }

    public static boolean shriekerRequiresCanSummon() {
        return read(SHRIEKER_REQUIRES_CAN_SUMMON);
    }

    public static double echoListenerRadiusMultiplier() {
        return read(ECHO_LISTENER_RADIUS_MULTIPLIER);
    }

    public static double lossySpeedPerCard() {
        return read(LOSSY_SPEED_PER_CARD);
    }

    public static double lossyEnergyMultiplierPerCard() {
        return read(LOSSY_ENERGY_MULTIPLIER_PER_CARD);
    }

    public static boolean collapseEnabled() {
        return read(COLLAPSE_ENABLED);
    }

    public static List<String> collapseExtraBlocks() {
        return read(COLLAPSE_EXTRA_BLOCKS).stream()
                .filter(Objects::nonNull)
                .map(String.class::cast)
                .toList();
    }

    public static long collapseThreshold() {
        return read(COLLAPSE_THRESHOLD);
    }
}
