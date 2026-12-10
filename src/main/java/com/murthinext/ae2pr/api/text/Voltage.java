package com.murthinext.ae2pr.api.text;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/**
 * 电压字样统一格式：颜色表、字样组件与语言键注入。
 * <p>
 * 名称类文本会被同步到客户端，只能用逐字符着色的纯原版组件；
 * 物品 Tooltip 由客户端自行渲染，可以使用 {@link #gradientLabel()} 启用动态渐变。
 * 语言键最后一段以电压名开头即可自动注入，如 {@code block.ae2pr.aev_input_bus}。
 */
public enum Voltage {
    PAST(0xE6E6E6, 0xCCCCCC, 0xF5F5F5, 0xB0B0B0),
    AEV(0x00FFFF),
    XPV(0xB8E4FF, 0x6FA2F2, 0x22409E);

    private static final float SPEED = 0.5F;
    private static final int XPV_ACCENT = 0x8FC4FF;
    private static final String SUFFIX = "tooltip.ae2pr.circuit.suffix";
    private static final String PAST_LABEL = "tooltip.ae2pr.circuit.past";
    private static final String PAST_PREFIX = "past_ex";

    private final int[] colors;

    Voltage(int... colors) {
        this.colors = colors;
    }

    public int[] colors() {
        return colors.clone();
    }

    public int accent() {
        return this == XPV ? XPV_ACCENT : colors[0];
    }

    // 逐字符写入颜色，可安全序列化
    public MutableComponent label() {
        MutableComponent label = Component.empty();
        String name = name();
        int count = Math.max(name.length() - 1, 1);
        for (int i = 0; i < name.length(); i++) {
            int color = ColorfulText.mix(colors, (float) i / count);
            label.append(Component.literal(String.valueOf(name.charAt(i))).withStyle(style -> style.withColor(color)));
        }
        return label;
    }

    public MutableComponent gradientLabel() {
        return ColorfulText.component(name(), ColorfulText.Mode.GRADIENT, SPEED, colors);
    }

    // 电路 Tooltip 行
    private MutableComponent circuitLabel() {
        return Component.empty()
                .append(gradientLabel())
                .append(Component.translatable(SUFFIX).withStyle(style -> style.withColor(accent())));
    }

    public static MutableComponent name(String descriptionId) {
        Voltage voltage = of(descriptionId);
        return voltage == null
                ? Component.translatable(descriptionId)
                : Component.translatable(descriptionId, voltage.label());
    }

    public static MutableComponent circuit(String tier) {
        if (tier.startsWith(PAST_PREFIX)) {
            return pastCircuit(Integer.parseInt(tier.substring(PAST_PREFIX.length())));
        }
        Voltage voltage = of(tier);
        return voltage == null ? Component.translatable(SUFFIX) : voltage.circuitLabel();
    }

    // PAST 的额外等级，0 为最低档
    public static String pastTier(int extra) {
        return PAST_PREFIX + extra;
    }

    private static MutableComponent pastCircuit(int extra) {
        String label = Component.translatable(PAST_LABEL, extra).getString();
        return ColorfulText.component(label, ColorfulText.Mode.SNOW, ColorfulText.DEFAULT_SPEED, PAST.colors())
                .append(Component.translatable(SUFFIX).withStyle(style -> style.withColor(PAST.accent())));
    }

    @Nullable
    public static Voltage of(String key) {
        String path = key.substring(key.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        for (Voltage voltage : values()) {
            String name = voltage.name().toLowerCase(Locale.ROOT);
            if (path.equals(name) || path.startsWith(name + "_")) {
                return voltage;
            }
        }
        return null;
    }
}
