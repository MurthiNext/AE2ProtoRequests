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
    PAST(ColorfulText.Mode.SNOW, 0xE6E6E6, 0xCCCCCC, 0xF5F5F5, 0xB0B0B0),
    AEV(ColorfulText.Mode.GRADIENT, 0x00FFFF),
    XPV(ColorfulText.Mode.GRADIENT, 0xB8E4FF, 0x6FA2F2, 0x22409E);

    private static final float SPEED = 0.5F;
    private static final String SUFFIX = "tooltip.ae2pr.circuit.suffix";
    private static final String PAST_LABEL = "tooltip.ae2pr.circuit.past";
    private static final String PAST_PREFIX = "past_ex";

    private final ColorfulText.Mode circuitMode;
    private final int[] colors;

    Voltage(ColorfulText.Mode circuitMode, int... colors) {
        this.circuitMode = circuitMode;
        this.colors = colors;
    }

    public int[] colors() {
        return colors.clone();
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

    // 电路 Tooltip 行：档位文字与配色特效分开给定，整行（含后缀）套用特效
    public static MutableComponent circuit(String tier, Voltage effect) {
        String name = circuitName(tier);
        if (name.isEmpty()) {
            return Component.translatable(SUFFIX);
        }
        return effect.circuitLine(name + Component.translatable(SUFFIX).getString());
    }

    private MutableComponent circuitLine(String text) {
        float speed = circuitMode == ColorfulText.Mode.SNOW ? ColorfulText.DEFAULT_SPEED : SPEED;
        return ColorfulText.component(text, circuitMode, speed, colors);
    }

    private static String circuitName(String tier) {
        String path = path(tier);
        if (path.startsWith(PAST_PREFIX)) {
            return Component.translatable(PAST_LABEL, path.substring(PAST_PREFIX.length()))
                    .getString();
        }
        Voltage voltage = of(path);
        return voltage == null ? "" : voltage.name();
    }

    public static MutableComponent name(String descriptionId) {
        Voltage voltage = of(descriptionId);
        return voltage == null
                ? Component.translatable(descriptionId)
                : Component.translatable(descriptionId, voltage.label());
    }

    // PAST 的额外等级，0 为最低档
    public static String pastTier(int extra) {
        return PAST_PREFIX + extra;
    }

    @Nullable
    public static Voltage of(String key) {
        String path = path(key);
        for (Voltage voltage : values()) {
            String name = voltage.name().toLowerCase(Locale.ROOT);
            if (path.equals(name) || path.startsWith(name + "_")) {
                return voltage;
            }
        }
        return null;
    }

    private static String path(String key) {
        return key.substring(key.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
