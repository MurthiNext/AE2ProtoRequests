package com.murthinext.ae2pr.third_party.merequester;

import com.mojang.blaze3d.platform.InputConstants;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.TextUtils;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class RequesterUtils {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{}");

    private RequesterUtils() {}

    public static String f(String input, Object... args) {
        for (Object arg : args) {
            String replacement = Matcher.quoteReplacement(String.valueOf(arg));
            input = PLACEHOLDER.matcher(input).replaceFirst(replacement);
        }
        for (int i = 0; i < args.length; i++) {
            input = input.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return input;
    }

    public static int fillColorAlpha(ChatFormatting color) {
        return ColorUtils.fillColorAlpha(color, 0xFFFFFF);
    }

    public static MutableComponent translate(String type, String key, Object... args) {
        return Component.translatable(getTranslationKey(type, key), args);
    }

    public static String translateAsString(String type, String key) {
        return translate(type, key).getString();
    }

    public static void addShiftInfoTooltip(List<Component> tooltip) {
        tooltip.add(Component.literal("» ")
                .withStyle(ChatFormatting.AQUA)
                .append(translate(
                        "tooltip",
                        "shift_for_more",
                        InputConstants.getKey("key.keyboard.left.shift").getDisplayName())));
    }

    public static <T> T cast(Object o, Class<T> clazz) {
        return clazz.cast(o);
    }

    private static String getTranslationKey(String type, String key) {
        return TextUtils.translationKey(type, ae2pr.MODID, key);
    }
}
