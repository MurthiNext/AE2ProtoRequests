package com.murthinext.ae2pr.api.machine.singleblock.client;

import com.murthinext.ae2pr.api.machine.client.GuiTextures;
import com.murthinext.ae2pr.api.machine.side.AutoTransfer;
import com.murthinext.ae2pr.api.machine.side.SideConfig;
import com.murthinext.ae2pr.api.machine.side.SideMode;
import com.murthinext.nextui.client.GuiExtraAreas;
import com.murthinext.nextui.client.GuiPanels;
import com.murthinext.nextui.client.GuiTooltips;
import com.murthinext.nextui.client.IconButton;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

// 主界面左侧独立弹出的面配置窗口
@OnlyIn(Dist.CLIENT)
final class SideConfigPanel {

    static final int WIDTH = 104;
    static final int HEIGHT = 84;

    private static final int STEP = 22;
    private static final int ORIGIN_X = 6;
    private static final int ORIGIN_Y = 18;
    private static final int TOGGLE_X = 78;

    private static final int COLOR_TITLE = 0x55FFFF;

    private final SideConfig config;
    private final Direction facing;
    private final Consumer<SideConfig.Button> clickHandler;

    SideConfigPanel(SideConfig config, Direction facing, Consumer<SideConfig.Button> clickHandler) {
        this.config = config;
        this.facing = facing;
        this.clickHandler = clickHandler;
    }

    public void render(GuiGraphics graphics, Font font, Rect2i bounds, int mouseX, int mouseY) {
        int x = bounds.getX();
        int y = bounds.getY();
        GuiPanels.panel(graphics, x, y, bounds.getWidth(), bounds.getHeight(), 0);
        graphics.drawString(
                font, Component.translatable("gui.ae2pr.side_config.title"), x + ORIGIN_X, y + 5, COLOR_TITLE, false);

        for (Face face : Face.values()) {
            int bx = x + face.x();
            int by = y + face.y();
            drawFaceButton(graphics, bx, by, config.get(face.resolve(facing)), mouseX, mouseY);
        }

        for (Action action : Action.values()) {
            drawIcon(graphics, x + toggleX(), y + action.y(), action.icon(config), mouseX, mouseY);
        }

        renderTooltip(graphics, font, x, y, mouseX, mouseY);
    }

    // 返回 true 表示点击已被窗口消费
    public boolean mouseClicked(double mouseX, double mouseY, int button, Rect2i bounds) {
        if (button != 0 || !GuiExtraAreas.contains(bounds, mouseX, mouseY)) {
            return false;
        }
        int x = bounds.getX();
        int y = bounds.getY();
        for (Face face : Face.values()) {
            if (isInside(mouseX, mouseY, x + face.x(), y + face.y())) {
                clickHandler.accept(SideConfig.Button.fromDirection(face.resolve(facing)));
                return true;
            }
        }
        for (Action action : Action.values()) {
            if (isInside(mouseX, mouseY, x + toggleX(), y + action.y())) {
                clickHandler.accept(action.button);
                return true;
            }
        }
        return true;
    }

    // 六个面按钮只靠纯色区分模式，不用图标
    private static void drawFaceButton(GuiGraphics graphics, int x, int y, SideMode mode, int mouseX, int mouseY) {
        GuiTextures.solidBlock(graphics, x, y, modeColor(mode), isInside(mouseX, mouseY, x, y));
    }

    private static int modeColor(SideMode mode) {
        return switch (mode) {
            case NONE -> GuiTextures.COLOR_NONE;
            case INPUT -> GuiTextures.COLOR_INPUT;
            case OUTPUT -> GuiTextures.COLOR_OUTPUT;
            case BOTH -> GuiTextures.COLOR_BOTH;
        };
    }

    private static void drawIcon(GuiGraphics graphics, int bx, int by, ResourceLocation icon, int mouseX, int mouseY) {
        GuiTextures.BUTTON_SKIN.drawFrame(graphics, bx, by, isInside(mouseX, mouseY, bx, by), false);
        IconButton.drawTexture(graphics, icon, bx, by);
    }

    private void renderTooltip(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
        for (Face face : Face.values()) {
            int bx = x + face.x();
            int by = y + face.y();
            if (!isInside(mouseX, mouseY, bx, by)) {
                continue;
            }
            Direction dir = face.resolve(facing);
            GuiTooltips.render(
                    graphics,
                    font,
                    List.of(face.label(), config.get(dir).displayName()),
                    mouseX,
                    mouseY);
            return;
        }
        int toggleX = x + toggleX();
        for (Action action : Action.values()) {
            if (isInside(mouseX, mouseY, toggleX, y + action.y())) {
                GuiTooltips.render(graphics, font, action.tooltip(config), mouseX, mouseY);
                return;
            }
        }
    }

    private static Component stateLine(boolean enabled) {
        return Component.translatable(enabled ? "gui.ae2pr.side_config.enabled" : "gui.ae2pr.side_config.disabled");
    }

    private static int toggleX() {
        return TOGGLE_X;
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y) {
        return GuiExtraAreas.contains(mouseX, mouseY, x, y, IconButton.SIZE, IconButton.SIZE);
    }

    // 0 顶，1 左，2 前，3 右，4 后，5 下；左右按玩家面向正面的直觉换算
    private enum Face {
        UP("up", 1, 0),
        LEFT("left", 0, 1),
        FRONT("front", 1, 1),
        RIGHT("right", 2, 1),
        BACK("back", 0, 2),
        DOWN("down", 1, 2);

        private final String key;
        private final int column;
        private final int row;

        Face(String key, int column, int row) {
            this.key = key;
            this.column = column;
            this.row = row;
        }

        private int x() {
            return ORIGIN_X + column * STEP;
        }

        private int y() {
            return ORIGIN_Y + row * STEP;
        }

        private Direction resolve(Direction facing) {
            return switch (this) {
                case UP -> Direction.UP;
                case LEFT -> facing.getClockWise();
                case FRONT -> facing;
                case RIGHT -> facing.getCounterClockWise();
                case BACK -> facing.getOpposite();
                case DOWN -> Direction.DOWN;
            };
        }

        private Component label() {
            return Component.translatable("gui.ae2pr.side_config.face." + key);
        }
    }

    private enum Action {
        AUTO_PULL(0, SideConfig.Button.AUTO_PULL, AutoTransfer.PULL),
        AUTO_PUSH(1, SideConfig.Button.AUTO_PUSH, AutoTransfer.PUSH),
        CLEAR(2, SideConfig.Button.CLEAR, null);

        private final int row;
        private final SideConfig.Button button;
        @Nullable
        private final AutoTransfer transfer;

        Action(int row, SideConfig.Button button, @Nullable AutoTransfer transfer) {
            this.row = row;
            this.button = button;
            this.transfer = transfer;
        }

        private int y() {
            return ORIGIN_Y + row * STEP;
        }

        private ResourceLocation icon(SideConfig config) {
            if (transfer == null) {
                return GuiTextures.CLEAR;
            }
            return GuiTextures.autoTransferIcon(transfer, config.isAutoTransfer(transfer));
        }

        private List<Component> tooltip(SideConfig config) {
            if (transfer == null) {
                return List.of(Component.translatable("gui.ae2pr.side_config.clear"));
            }
            return List.of(
                    Component.translatable(transfer.panelTitleKey()),
                    stateLine(config.isAutoTransfer(transfer)));
        }
    }
}
