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

    // integration
    // .jei
    public static final Supplier<Boolean> BLOCK_TRANSFER_MODULE =
            CONFIG.bool("integration.jei.blockTransferModule", true, "JEI 转移配方到样板时是否阻止写入多方块模块需求");
    public static final Supplier<Boolean> BLOCK_TRANSFER_CATALYST =
            CONFIG.bool("integration.jei.blockTransferCatalyst", false, "JEI 转移配方到样板时是否阻止写入催化剂输入");

    // change
    public static final Supplier<Boolean> ENABLE_ACCELERATED_GUIDEME =
            CONFIG.bool("change.enableAcceleratedGuideME", true, "是否启用本模组对 GuideME 的 VBO 缓存优化等加速渲染特性");

    public static final ForgeConfigSpec SPEC = CONFIG.build();

    private ClientConfig() {}
}
