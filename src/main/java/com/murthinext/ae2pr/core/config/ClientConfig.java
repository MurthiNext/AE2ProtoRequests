package com.murthinext.ae2pr.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final String FILE_NAME = "ae2pr-client.toml";

    private static final ConfigBuilder CONFIG = new ConfigBuilder(null);

    public static final Notification NOTIFICATION = CONFIG.section("notification", Notification::new);
    public static final Effect EFFECT = CONFIG.section("effect", Effect::new);
    public static final Tooltip TOOLTIP = CONFIG.section("tooltip", Tooltip::new);

    public static final ForgeConfigSpec SPEC = CONFIG.build();

    private ClientConfig() {}

    public static final class Notification {
        public final ConfigEntry<Boolean> notifyOnFailure =
                CONFIG.bool("notifyOnFailure", true, "重复订单失败时是否发送无线终端通知");

        private Notification() {}
    }

    public static final class Effect {
        public final ConfigEntry<Double> echoStepVolumeMultiplier =
                CONFIG.doubleRange("echoStepVolumeMultiplier", 6.0, 1.0, 64.0, "回声效果下脚步声的音量倍率");

        private Effect() {}
    }

    public static final class Tooltip {
        public final ConfigEntry<Boolean> upgradeCardShiftForSupported =
                CONFIG.bool("upgradeCardShiftForSupported", true, "是否仅在按住 Shift 时显示升级卡的可用机器列表");

        private Tooltip() {}
    }
}
