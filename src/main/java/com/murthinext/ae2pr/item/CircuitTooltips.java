package com.murthinext.ae2pr.item;

import com.murthinext.ae2pr.api.text.Voltage;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class CircuitTooltips {

    private static final String SUFFIX = "tooltip.ae2pr.circuit.suffix";
    private static final String PAST_LABEL = "tooltip.ae2pr.circuit.past";
    private static final String PAST_PREFIX = "past_ex";

    private CircuitTooltips() {}

    // PAST 的额外等级，0 为最低档
    public static String pastTier(int extra) {
        return PAST_PREFIX + extra;
    }

    // 电路 Tooltip 行：档位文字与配色特效分开给定，整行（含后缀）套用特效
    public static MutableComponent circuit(String tier, Voltage effect) {
        String name = circuitName(tier);
        if (name.isEmpty()) {
            return Component.translatable(SUFFIX);
        }
        return effect.styledText(name + Component.translatable(SUFFIX).getString());
    }

    private static String circuitName(String tier) {
        String path = tier.substring(tier.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (path.startsWith(PAST_PREFIX)) {
            return Component.translatable(PAST_LABEL, path.substring(PAST_PREFIX.length()))
                    .getString();
        }
        Voltage voltage = Voltage.of(path);
        return voltage == null ? "" : voltage.name();
    }
}
