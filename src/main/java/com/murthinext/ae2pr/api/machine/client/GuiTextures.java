package com.murthinext.ae2pr.api.machine.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.RedstoneMode;
import com.murthinext.ae2pr.api.machine.side.AutoTransfer;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.nextui.client.IconButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

// 界面通用贴图与配色：贴图全部集中在 textures/gui 下，按钮框统一 18x18
public final class GuiTextures {

    public static final IconButton.Skin BUTTON_SKIN = new IconButton.Skin(
            Ids.of("textures/gui/button.png"),
            Ids.of("textures/gui/button_hover.png"),
            Ids.of("textures/gui/button_selected.png"));

    public static final ResourceLocation CLEAR = Ids.of("textures/gui/clear.png");
    public static final ResourceLocation GUIDE = Ids.of("textures/gui/guide.png");
    public static final ResourceLocation SIDE_CONFIG = Ids.of("textures/gui/side_config.png");
    public static final ResourceLocation ISOLATION_ON = Ids.of("textures/gui/isolation_on.png");
    public static final ResourceLocation ISOLATION_OFF = Ids.of("textures/gui/isolation_off.png");
    public static final ResourceLocation PULL_ON = Ids.of("textures/gui/pull_on.png");
    public static final ResourceLocation PULL_OFF = Ids.of("textures/gui/pull_off.png");
    public static final ResourceLocation PUSH_ON = Ids.of("textures/gui/push_on.png");
    public static final ResourceLocation PUSH_OFF = Ids.of("textures/gui/push_off.png");
    public static final ResourceLocation WORK_SWITCH_ON = Ids.of("textures/gui/work_switch_on.png");
    public static final ResourceLocation WORK_SWITCH_OFF = Ids.of("textures/gui/work_switch_off.png");
    public static final ResourceLocation REPEAT = Ids.of("textures/gui/repeat_blue.png");
    public static final ResourceLocation REDSTONE_IGNORE = Ids.of("textures/gui/redstone_ignore.png");
    public static final ResourceLocation REDSTONE_HIGH = Ids.of("textures/gui/redstone_high.png");
    public static final ResourceLocation REDSTONE_LOW = Ids.of("textures/gui/redstone_low.png");

    public static final ResourceLocation TAB_HOME = Ids.of("textures/gui/tab_home.png");
    public static final ResourceLocation TAB_DATA = Ids.of("textures/gui/tab_data.png");

    public static final ResourceLocation UPGRADE_WATERMARK = Ids.of("textures/gui/watermark/upgrade.png");
    public static final ResourceLocation BASE_UPGRADE_WATERMARK = Ids.of("textures/gui/watermark/base_upgrade.png");
    public static final ResourceLocation PATTERN_WATERMARK = Ids.of("textures/gui/watermark/pattern.png");
    public static final int WATERMARK_SIZE = 16;

    // 纯色块的描边，取 AE2 的深钢色
    public static final int COLOR_SOLID_BORDER = 0xFF413F54;
    // 面模式语义色：红=输入（拉取），蓝=输出（推出），紫=均可，灰=无
    public static final int COLOR_INPUT = 0xFFDB7573;
    public static final int COLOR_OUTPUT = 0xFF73A3DB;
    public static final int COLOR_BOTH = 0xFF8773DB;
    public static final int COLOR_NONE = 0xFF6E7381;

    private GuiTextures() {}

    public static ResourceLocation autoTransferIcon(AutoTransfer transfer, boolean enabled) {
        return switch (transfer) {
            case PULL -> enabled ? PULL_ON : PULL_OFF;
            case PUSH -> enabled ? PUSH_ON : PUSH_OFF;
        };
    }

    public static ResourceLocation redstoneIcon(RedstoneMode mode) {
        return switch (mode) {
            case IGNORE -> REDSTONE_IGNORE;
            case HIGH -> REDSTONE_HIGH;
            case LOW -> REDSTONE_LOW;
        };
    }

    // 纯色立体块：深色描边 + 顶面亮边 + 底部压边，配色由调用方按语义给定
    public static void solidBlock(GuiGraphics graphics, int x, int y, int color, boolean hovered) {
        int size = IconButton.SIZE;
        int rim = ColorUtils.lighten(color, hovered ? 0.45F : 0.28F);
        int shade = ColorUtils.darken(color, 0.22F);
        graphics.fill(x, y, x + size, y + size, COLOR_SOLID_BORDER);
        graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, color);
        graphics.fill(x + 1, y + 1, x + size - 1, y + 2, rim);
        graphics.fill(x + 1, y + size - 2, x + size - 1, y + size - 1, shade);
    }

    // 空槽位的水印图标，绘制于槽底之上、物品之下
    public static void watermark(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(texture, x, y, 0, 0.0F, 0.0F, WATERMARK_SIZE, WATERMARK_SIZE, WATERMARK_SIZE, WATERMARK_SIZE);
        RenderSystem.disableBlend();
    }
}
