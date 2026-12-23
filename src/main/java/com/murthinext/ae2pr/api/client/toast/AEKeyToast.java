package com.murthinext.ae2pr.api.client.toast;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

// 通用提示：AEKey 图标 + 标题 + 自动折行的正文
@OnlyIn(Dist.CLIENT)
public final class AEKeyToast implements Toast {

    private static final long DEFAULT_VISIBLE_TIME = 2500;
    private static final int DEFAULT_TEXT_COLOR = 0xFF000000;
    private static final int ICON_X = 8;
    private static final int ICON_Y = 8;
    private static final int TEXT_X = 30;
    private static final int TITLE_Y = 7;
    private static final int BODY_Y = 18;
    private static final int BODY_RIGHT_MARGIN = 5;

    private final @Nullable AEKey what;
    private final Component title;
    private final int titleColor;
    private final long visibleTime;
    private final List<FormattedCharSequence> lines;
    private final int height;

    private AEKeyToast(
            @Nullable AEKey what, Component title, int titleColor, long visibleTime, List<Component> bodyLines) {
        this.what = what;
        this.title = title;
        this.titleColor = titleColor;
        this.visibleTime = visibleTime;
        var font = Minecraft.getInstance().font;
        var wrapped = new ArrayList<FormattedCharSequence>();
        for (var line : bodyLines) {
            wrapped.addAll(font.split(line, width() - TEXT_X - BODY_RIGHT_MARGIN));
        }
        this.lines = wrapped;
        this.height = Toast.super.height() + Math.max(0, lines.size() - 1) * font.lineHeight;
    }

    public static void show(@Nullable AEKey what, Component title, int titleColor, Component... bodyLines) {
        show(what, title, titleColor, List.of(bodyLines));
    }

    public static void show(@Nullable AEKey what, Component title, int titleColor, List<Component> bodyLines) {
        show(what, title, titleColor, DEFAULT_VISIBLE_TIME, bodyLines);
    }

    public static void show(
            @Nullable AEKey what, Component title, int titleColor, long visibleTime, List<Component> bodyLines) {
        Minecraft.getInstance().getToasts().addToast(new AEKeyToast(what, title, titleColor, visibleTime, bodyLines));
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toasts, long timeSinceLastVisible) {
        var font = Minecraft.getInstance().font;
        graphics.blit(TEXTURE, 0, 0, 0, 32, width(), 8);
        int middleHeight = height - 16;
        for (int middleY = 0; middleY < middleHeight; middleY += 16) {
            graphics.blit(TEXTURE, 0, 8 + middleY, 0, 32 + 8, width(), Math.min(middleHeight - middleY, 16));
        }
        graphics.blit(TEXTURE, 0, height - 8, 0, 32 + 32 - 8, width(), 8);

        graphics.drawString(font, title, TEXT_X, TITLE_Y, titleColor, false);
        int lineY = BODY_Y;
        for (var line : lines) {
            graphics.drawString(font, line, TEXT_X, lineY, DEFAULT_TEXT_COLOR, false);
            lineY += font.lineHeight;
        }
        if (what != null) {
            AEKeyRendering.drawInGui(Minecraft.getInstance(), graphics, ICON_X, ICON_Y, what);
        }

        return timeSinceLastVisible >= visibleTime ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public int height() {
        return height;
    }
}
