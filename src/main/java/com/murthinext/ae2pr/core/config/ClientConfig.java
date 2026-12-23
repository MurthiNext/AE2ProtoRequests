package com.murthinext.ae2pr.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final String FILE_NAME = "ae2pr-client.toml";

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.BooleanValue NOTIFY_WHEN_REPEAT_ORDER_FAILED;
    private static final ForgeConfigSpec.DoubleValue ECHO_STEP_VOLUME_MULTIPLIER;
    private static final ForgeConfigSpec.BooleanValue UPGRADE_CARD_SHIFT_FOR_SUPPORTED;

    public static final ForgeConfigSpec SPEC;

    static {
        BUILDER.push("notification");
        NOTIFY_WHEN_REPEAT_ORDER_FAILED = BUILDER.comment("重复订单失败时是否发送无线终端通知").define("notifyOnFailure", true);
        BUILDER.pop();

        BUILDER.push("effect");
        ECHO_STEP_VOLUME_MULTIPLIER =
                BUILDER.comment("回声效果下脚步声的音量倍率").defineInRange("echoStepVolumeMultiplier", 6.0, 1.0, 64.0);
        BUILDER.pop();

        BUILDER.push("tooltip");
        UPGRADE_CARD_SHIFT_FOR_SUPPORTED =
                BUILDER.comment("是否仅在按住 Shift 时显示升级卡的可用机器列表").define("upgradeCardShiftForSupported", true);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private ClientConfig() {}

    // 客户端配置未加载时回退到默认值
    private static <T> T read(ForgeConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static boolean notifyWhenRepeatOrderFailed() {
        return read(NOTIFY_WHEN_REPEAT_ORDER_FAILED);
    }

    public static double echoStepVolumeMultiplier() {
        return read(ECHO_STEP_VOLUME_MULTIPLIER);
    }

    public static boolean upgradeCardShiftForSupported() {
        return read(UPGRADE_CARD_SHIFT_FOR_SUPPORTED);
    }
}
