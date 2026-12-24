package com.murthinext.ae2pr.core.config;

import java.util.function.Supplier;
import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final String FILE_NAME = "ae2pr-client.toml";

    private static final ConfigBuilder CONFIG = new ConfigBuilder(null);

    // notification
    public static final Supplier<Boolean> NOTIFY_ON_FAILURE =
            CONFIG.bool("notification.notifyOnFailure", true, "重复订单失败时是否发送无线终端通知");

    // effect
    public static final Supplier<Double> ECHO_STEP_VOLUME_MULTIPLIER =
            CONFIG.range("effect.echoStepVolumeMultiplier", 6.0, 1.0, 64.0, "回声效果下脚步声的音量倍率");

    // tooltip
    public static final Supplier<Boolean> UPGRADE_CARD_SHIFT_FOR_SUPPORTED =
            CONFIG.bool("tooltip.upgradeCardShiftForSupported", true, "是否仅在按住 Shift 时显示升级卡的可用机器列表");
    public static final Supplier<Boolean> ENABLE_COLORFUL_TOOLTIP =
            CONFIG.bool("tooltip.enableColorfulTooltip", true, "是否启用动态彩色 Tooltip，关闭后回退到静态 Tooltip");

    public static final ForgeConfigSpec SPEC = CONFIG.build();

    private ClientConfig() {}
}
