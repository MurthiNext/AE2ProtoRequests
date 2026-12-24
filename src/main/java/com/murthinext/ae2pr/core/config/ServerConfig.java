package com.murthinext.ae2pr.core.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.murthinext.ae2pr.api.EnergyAmount;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.core.network.ServerConfigSyncPacket;
import java.nio.charset.StandardCharsets;
import java.util.List;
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

    public static final RepeatOrder REPEAT_ORDER = CONFIG.section("repeatOrder", RepeatOrder::new);
    public static final RedstoneRequester REDSTONE_REQUESTER =
            CONFIG.section("redstoneRequester", RedstoneRequester::new);
    public static final Machine MACHINE = CONFIG.section("machine", Machine::new);
    public static final Sculk SCULK = CONFIG.section("sculk", Sculk::new);
    public static final Balance BALANCE = CONFIG.section("balance", Balance::new);
    public static final Collapse COLLAPSE = CONFIG.section("collapse", Collapse::new);
    public static final Change CHANGE = CONFIG.section("change", Change::new);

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

    public static final class RepeatOrder {
        public final ConfigEntry<Integer> maxRounds =
                CONFIG.intRange("maxRounds", Integer.MAX_VALUE, 1, Integer.MAX_VALUE, "单次重复下单允许的最大轮数");
        public final ConfigEntry<Integer> retryCount = CONFIG.intRange("retryCount", 3, 0, 100, "开始下一轮失败后的重试次数");
        public final ConfigEntry<Integer> retryIntervalTicks =
                CONFIG.intRange("retryIntervalTicks", 20, 1, 72000, "相邻两次重试之间的间隔（ticks）");

        private RepeatOrder() {}
    }

    public static final class RedstoneRequester {
        public final ConfigEntry<Integer> slots = CONFIG.intRange("slots", 5, 1, 63, "ME 红石请求器可标记的物品数量");
        public final ConfigEntry<Double> idleEnergy =
                CONFIG.doubleRange("idleEnergy", 5.0, 0.0, EnergyAmount.MAX, "ME 红石请求器空闲时从网络抽取的能量（AE）");
        public final ConfigEntry<Boolean> requireChannel = CONFIG.bool("requireChannel", true, "ME 红石请求器是否需要占用一个网络频道");

        private RedstoneRequester() {}
    }

    public static final class Machine {
        public final CrystalAssemblyLine crystalAssemblyLine =
                CONFIG.section("crystalAssemblyLine", CrystalAssemblyLine::new);

        private Machine() {}
    }

    public static final class CrystalAssemblyLine {
        public final ConfigEntry<Boolean> itemInputsOrdered = CONFIG.bool("itemInputsOrdered", true, "水晶装配线物品输入是否有序");
        public final ConfigEntry<Boolean> fluidInputsOrdered =
                CONFIG.bool("fluidInputsOrdered", false, "水晶装配线流体输入是否有序");

        private CrystalAssemblyLine() {}
    }

    public static final class Sculk {
        public final ConfigEntry<Boolean> shriekerRequiresCanSummon =
                CONFIG.bool("shriekerRequiresCanSummon", false, "通过幽匿尖啸体升级有瑕幽匿水晶母岩时，是否要求尖啸体自身能够生成坚守者（can_summon）");
        public final ConfigEntry<Double> echoListenerRadiusMultiplier = CONFIG.doubleRange(
                "echoListenerRadiusMultiplier", 1.75, 1.0, 2.0, "回声效果下幽匿感测体等振动监听范围的倍率，上限受振动事件派发半径限制");

        private Sculk() {}
    }

    public static final class Balance {
        public final ConfigEntry<Boolean> enableSuperStackCard =
                CONFIG.bool("enableSuperStackCard", true, "是否启用超级堆叠卡的效果");

        private Balance() {}
    }

    public static final class Collapse {
        public final ConfigEntry<Boolean> enableCollapse = CONFIG.bool(
                "enableCollapse", true, "是否允许机器被破坏时把超量内容压成坍缩物品存储元件", "开启后默认兼容本模组仓室与 AE 系列（接口、样板供应器等使用 AE2 通用库存的机器）");
        public final ConfigEntry<List<String>> extraEnableCollapse = CONFIG.stringList(
                "extraEnableCollapse",
                List.of(),
                entry -> entry instanceof String text && !text.isBlank(),
                "额外允许坍缩的方块，格式为 modid:itemid 或 modid:*",
                "为这些方块读取 Forge 物品能力中的内容；modid:* 表示该模组全部方块");
        public final ConfigEntry<Long> threshold =
                CONFIG.longRange("threshold", 32768L, 1L, Long.MAX_VALUE, "触发坍缩的物品数量阈值");

        private Collapse() {}
    }

    public static final class Change {
        public final ConfigEntry<Boolean> enableUsableFluixPearl =
                CONFIG.bool("enableUsableFluixPearl", true, "是否启用福鲁伊克斯珍珠的使用特性");
        public final ConfigEntry<Boolean> enableSpecialMeteorite =
                CONFIG.bool("enableSpecialMeteorite", true, "是否启用本模组提供的特殊陨石替换原版陨石");
        public final ConfigEntry<Boolean> enableBetterMatterCannon =
                CONFIG.bool("enableBetterMatterCannon", true, "是否启用物质炮的手感优化特性");

        private Change() {}
    }
}
