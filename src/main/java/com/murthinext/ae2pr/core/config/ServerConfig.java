package com.murthinext.ae2pr.core.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.core.network.ServerConfigSyncPacket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class ServerConfig {
    public static final String FILE_NAME = "ae2pr-server.toml";

    private static final ConfigBuilder CONFIG =
            new ConfigBuilder("Server config not loaded yet, falling back to defaults");

    // integration
    // .ae2
    // ..repeatOrder
    public static final Supplier<Integer> REPEAT_ORDER_MAX_ROUNDS = CONFIG.range(
            "integration.ae2.repeatOrder.maxRounds", Integer.MAX_VALUE, 1, Integer.MAX_VALUE, "单次重复下单允许的最大轮数");
    public static final Supplier<Integer> REPEAT_ORDER_RETRY_COUNT =
            CONFIG.range("integration.ae2.repeatOrder.retryCount", 3, 0, 100, "开始下一轮失败后的重试次数");
    public static final Supplier<Integer> REPEAT_ORDER_RETRY_INTERVAL_TICKS =
            CONFIG.range("integration.ae2.repeatOrder.retryIntervalTicks", 20, 1, 72000, "相邻两次重试之间的间隔（ticks）");

    // .gtceu
    public static final Supplier<Boolean> ALLOW_GT_HATCHES =
            CONFIG.bool("integration.gtceu.allowGTHatches", true, "是否允许本模组多方块使用 GTCEu 常规物品总线、流体仓（1x/4x/9x）与双仓");
    public static final Supplier<Boolean> ENABLE_GT_POLLUTION = CONFIG.bool(
            "integration.gtceu.enableGTPollution",
            false,
            "是否允许本模组产生 GTCEu 环境污染（熔岩冶炼炉按电力高炉标准排放，需同时开启 GTM 本身的 environmentalHazards）");
    public static final Supplier<Boolean> NEED_GT_VEIN_FOR_SEMI_VOID_MINING = CONFIG.bool(
            "integration.gtceu.needVeinForSemiVoidMining",
            false,
            "开启后，半虚空采矿仅在采集点位于对应 GTCEu 矿脉 XZ 范围内时才允许抽取该矿脉的 GT 矿石（非 GT 矿石不受影响）");

    // device
    // .redstoneRequester
    public static final Supplier<Integer> REDSTONE_REQUESTER_SLOTS =
            CONFIG.range("device.redstoneRequester.slots", 5, 1, 63, "ME 红石请求器可标记的物品数量");
    public static final Supplier<Double> REDSTONE_REQUESTER_IDLE_ENERGY = CONFIG.range(
            "device.redstoneRequester.idleEnergy", 5.0, 0.0, (double) Long.MAX_VALUE, "ME 红石请求器空闲时从网络抽取的能量（AE）");
    public static final Supplier<Boolean> REDSTONE_REQUESTER_REQUIRE_CHANNEL =
            CONFIG.bool("device.redstoneRequester.requireChannel", true, "ME 红石请求器是否需要占用一个网络频道");

    // machine
    // .crystalAssemblyLine
    public static final Supplier<Boolean> CRYSTAL_ASSEMBLY_LINE_ITEM_INPUTS_ORDERED =
            CONFIG.bool("machine.crystalAssemblyLine.itemInputsOrdered", true, "水晶装配线物品输入是否有序");
    public static final Supplier<Boolean> CRYSTAL_ASSEMBLY_LINE_FLUID_INPUTS_ORDERED =
            CONFIG.bool("machine.crystalAssemblyLine.fluidInputsOrdered", false, "水晶装配线流体输入是否有序");

    // .mining
    public static final Supplier<Double> MINER_LOCAL_BIOME_MULTIPLIER = CONFIG.range(
            "machine.mining.localBiomeMultiplier", 2.0, 1.0, 10.0, "半虚空采矿命中本地生物群系专属矿石时的权重加成倍率（设为 1.0 关闭加成）");
    public static final Supplier<Boolean> MINER_ENABLE_ORE_ENRICHMENT =
            CONFIG.bool("machine.mining.enableOreEnrichment", true, "采矿机直接挖掘矿石方块时是否启用超富集产出");

    // feature
    // .sculk
    public static final Supplier<Boolean> SHRIEKER_REQUIRES_CAN_SUMMON = CONFIG.bool(
            "feature.sculk.shriekerRequiresCanSummon", false, "通过幽匿尖啸体升级有瑕幽匿水晶母岩时，是否要求尖啸体自身能够生成坚守者（can_summon）");
    public static final Supplier<Double> ECHO_LISTENER_RADIUS_MULTIPLIER = CONFIG.range(
            "feature.sculk.echoListenerRadiusMultiplier", 1.75, 1.0, 2.0, "回声效果下幽匿感测体等振动监听范围的倍率，上限受振动事件派发半径限制");

    // .collapse
    public static final Supplier<Boolean> ENABLE_COLLAPSE = CONFIG.bool(
            "feature.collapse.enableCollapse",
            true,
            "是否允许机器被破坏时把超量内容压成坍缩物品存储元件",
            "开启后默认兼容本模组仓室与 AE 系列（接口、样板供应器等使用 AE2 通用库存的机器）");
    public static final Supplier<List<String>> EXTRA_ENABLE_COLLAPSE = CONFIG.stringList(
            "feature.collapse.extraEnableCollapse",
            List.of(),
            entry -> entry instanceof String text && !text.isBlank(),
            "额外允许坍缩的方块，格式为 modid:itemid 或 modid:*",
            "为这些方块读取 Forge 物品能力中的内容；modid:* 表示该模组全部方块");
    public static final Supplier<Long> COLLAPSE_THRESHOLD =
            CONFIG.range("feature.collapse.threshold", 32768L, 1L, Long.MAX_VALUE, "触发坍缩的物品数量阈值");

    // .dense_matter_cannon
    public static final Supplier<Boolean> DENSE_MATTER_CANNON_ENABLE_BLOCK_DAMAGE =
            CONFIG.bool("feature.dense_matter_cannon.enableBlockDamage", true, "是否允许致密物质炮破坏方块");

    // balance
    public static final Supplier<Boolean> ENABLE_SUPER_STACK_CARD =
            CONFIG.bool("balance.enableSuperStackCard", true, "是否启用超级堆叠卡的效果");
    public static final Supplier<Integer> SUPER_STACK_AMOUNT =
            CONFIG.range("balance.superStackAmount", Integer.MAX_VALUE, 1, Integer.MAX_VALUE, "超级堆叠卡将槽位堆叠上限提升到的目标值");
    public static final Supplier<Boolean> ENABLE_ANGEL_HALO_PROTECTION =
            CONFIG.bool("balance.enableAngelHaloProtection", true, "是否启用穿戴天使之环时的保护效果");
    public static final Supplier<Integer> ANGEL_HALO_PROTECTION_LEVEL = CONFIG.range(
            "balance.angelHaloProtectionLevel",
            5,
            1,
            10,
            "天使之环保护强度等级",
            "1：基础保护（免疫常规伤害及击退/着火/冰冻/缺氧/爆炸/雷击/护甲损耗）",
            "2：穿透与异常治疗免疫（额外免疫 /kill、虚空、穿透无敌伤害、直接 actuallyHurt 与负数/溢出/NaN 治疗）",
            "3：锁血与死亡拦截（额外启用血量只增不减下限锁定，拦截 die/LivingDeathEvent/tickDeath 与客户端受击红闪）",
            "4：存活与移除防护（额外覆写存活判定、保护最大生命值下限，拦截非法实体移除与非授权死亡界面包）",
            "5：底层同步与自愈（额外拦截 SynchedEntityData 直接改血，并在读取与每刻自愈反射篡改）");

    // change
    public static final Supplier<Boolean> ENABLE_USABLE_FLUIX_PEARL =
            CONFIG.bool("change.enableUsableFluixPearl", true, "是否启用福鲁伊克斯珍珠的使用特性");
    public static final Supplier<Boolean> ENABLE_SPECIAL_METEORITE =
            CONFIG.bool("change.enableSpecialMeteorite", true, "是否启用本模组提供的特殊陨石替换原版陨石");
    public static final Supplier<Boolean> ENABLE_BETTER_MATTER_CANNON =
            CONFIG.bool("change.enableBetterMatterCannon", true, "是否启用物质炮的手感优化特性");
    public static final Supplier<Boolean> ENABLE_EDITABLE_MATTER_CANNON =
            CONFIG.bool("change.enableEditableMatterCannon", true, "是否启用物质炮在元件工作台中的编辑操作");

    // explode
    public static final Supplier<Boolean> ENABLE_EXPLODE_HURT =
            CONFIG.bool("explode.enableHurt", true, "本模组引发的爆炸是否对实体造成伤害与击退");
    public static final Supplier<Boolean> ENABLE_EXPLODE_DESTROY =
            CONFIG.bool("explode.enableDestroy", true, "本模组引发的爆炸是否破坏方块（本身不会破坏方块的爆炸不受此控制）");

    public static final ForgeConfigSpec SPEC = CONFIG.build();

    private ServerConfig() {}

    public static void onReload(ModConfigEvent.Reloading event) {
        ModConfig config = event.getConfig();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (config.getSpec() == SPEC && config.getConfigData() instanceof CommentedFileConfig && server != null) {
            byte[] snapshot = TomlFormat.instance()
                    .createWriter()
                    .writeToString(config.getConfigData())
                    .getBytes(StandardCharsets.UTF_8);
            server.execute(
                    () -> ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new ServerConfigSyncPacket(snapshot)));
        }
    }
}
