package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.machine.multiblock.client.AbstractMultiblockControllerScreen;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.nextui.client.GuiTooltips;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

final class Screen extends AbstractMultiblockControllerScreen<Menu> {

    private static final int STORED_Y = CHANNEL_Y + LABEL_STEP;
    private static final int CAPACITY_Y = STORED_Y + LABEL_STEP;

    // 主页下方 60 秒 I/O 波峰图表区域（填满至物品栏分割线上方）
    private static final int GRAPH_X = 7;
    private static final int GRAPH_Y = CAPACITY_Y + LABEL_STEP + 1;
    private static final int GRAPH_W = 162;
    private static final int GRAPH_BOTTOM_GAP = 6;
    private static final int PLOT_INSET_X = 2;
    private static final int PLOT_TOP_OFFSET = 11;
    private static final int PLOT_BOTTOM_INSET = 2;

    private static final int GRAPH_BG = 0xFF0E1722;
    private static final int GRAPH_BORDER = 0xFF2B465E;
    private static final int GRAPH_GRID = 0xFF1A2C3D;
    private static final int GRAPH_CURSOR = 0x99E6F7FF;

    private static final int COLOR_IN_LINE = 0xFF55D8FF;
    private static final int COLOR_IN_FILL = 0x4055D8FF;
    private static final int COLOR_OUT_LINE = 0xFFFF7A45;
    private static final int COLOR_OUT_FILL = 0x38FF7A45;
    private static final int COLOR_SCALE = 0x8AA6BC;

    Screen(Menu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    @Nullable
    protected ItemLike upgradeMachine() {
        return null;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        if (!isDataPage()) {
            renderIoGraphBackground(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderHomeLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(
                font,
                Component.translatable(
                        menu.isFormed() ? "gui.ae2pr.multiblock.formed" : "gui.ae2pr.multiblock.unformed"),
                TEXT_X,
                STATUS_Y,
                menu.isFormed() ? COLOR_OK : COLOR_FAIL,
                false);
        graphics.drawString(font, menu.getChannelSupply().coloredText(), TEXT_X, CHANNEL_Y, COLOR_INFO, false);
        graphics.drawString(
                font,
                storedText(),
                TEXT_X,
                STORED_Y,
                menu.isFormed() ? COLOR_INFO : COLOR_GRAY,
                false);
        graphics.drawString(
                font,
                capacityText(),
                TEXT_X,
                CAPACITY_Y,
                menu.isFormed() ? COLOR_INFO : COLOR_GRAY,
                false);
        renderIoGraphHeader(graphics);
    }

    @Override
    protected void renderDataLabels(GuiGraphics graphics) {
        String notApplicable =
                Component.translatable("gui.ae2pr.multiblock.data.not_applicable").getString();
        String[] keys = {
            "gui.ae2pr.multiblock.data.speed",
            "gui.ae2pr.multiblock.data.energy",
            "gui.ae2pr.multiblock.data.parallel"
        };
        for (int row = 0; row < keys.length; row++) {
            graphics.drawString(
                    font,
                    Component.translatable(keys[row], notApplicable),
                    TEXT_X,
                    DATA_Y + row * DATA_STEP,
                    COLOR_GRAY,
                    false);
        }
    }

    @Override
    protected boolean renderDataTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        return false;
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (renderToolbarTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        if (isDataPage()) {
            return false;
        }
        if (renderChannelTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        Component stored = storedText();
        if (isHovering(TEXT_X, STORED_Y, font.width(stored), font.lineHeight, mouseX, mouseY)) {
            double max = menu.getMaxPower();
            double ratio = max > 0.0 ? Math.min(1.0, menu.getStoredPower() / max) : 0.0;
            GuiTooltips.render(
                    graphics,
                    font,
                    List.of(Component.translatable("gui.ae2pr.battery_station.fill", AmountText.percent(ratio, 2))),
                    mouseX,
                    mouseY);
            return true;
        }
        Component capacity = capacityText();
        if (isHovering(TEXT_X, CAPACITY_Y, font.width(capacity), font.lineHeight, mouseX, mouseY)) {
            GuiTooltips.render(
                    graphics,
                    font,
                    List.of(Component.translatable(
                            "gui.ae2pr.battery_station.cells",
                            AmountText.exact(menu.getCellCount()),
                            AmountText.exact(menu.getLayers()))),
                    mouseX,
                    mouseY);
            return true;
        }
        int hoveredSecond = hoveredGraphIndex(mouseX, mouseY);
        if (hoveredSecond >= 0) {
            int secondsAgo = Controller.HISTORY_SECONDS - 1 - hoveredSecond;
            double inVal = menu.getInputPeaks()[hoveredSecond];
            double outVal = menu.getOutputPeaks()[hoveredSecond];
            Component timeLabel = secondsAgo == 0
                    ? Component.translatable("gui.ae2pr.battery_station.graph.now")
                    : Component.translatable("gui.ae2pr.battery_station.graph.ago", secondsAgo);
            GuiTooltips.render(
                    graphics,
                    font,
                    List.of(
                            timeLabel,
                            Component.translatable(
                                    "gui.ae2pr.battery_station.graph.in", AmountText.exact(Math.round(inVal))),
                            Component.translatable(
                                    "gui.ae2pr.battery_station.graph.out", AmountText.exact(Math.round(outVal)))),
                    mouseX,
                    mouseY);
            return true;
        }
        return false;
    }

    @Override
    public List<Area> getCustomAreas() {
        return List.of();
    }

    private Component storedText() {
        return Component.translatable(
                "gui.ae2pr.battery_station.stored", AmountText.exact((long) Math.floor(menu.getStoredPower())));
    }

    private Component capacityText() {
        return Component.translatable(
                "gui.ae2pr.battery_station.limit", AmountText.exact((long) Math.floor(menu.getMaxPower())));
    }

    private int graphHeight() {
        return Math.max(24, playerInventoryLayout().y() - GRAPH_BOTTOM_GAP - GRAPH_Y);
    }

    private void renderIoGraphBackground(GuiGraphics graphics, int mouseX, int mouseY) {
        int gx = leftPos + GRAPH_X;
        int gy = topPos + GRAPH_Y;
        int gh = graphHeight();
        graphics.fill(gx, gy, gx + GRAPH_W, gy + gh, GRAPH_BORDER);
        graphics.fill(gx + 1, gy + 1, gx + GRAPH_W - 1, gy + gh - 1, GRAPH_BG);

        int plotX = gx + PLOT_INSET_X;
        int plotY = gy + PLOT_TOP_OFFSET;
        int plotW = GRAPH_W - PLOT_INSET_X * 2;
        int plotH = gh - PLOT_TOP_OFFSET - PLOT_BOTTOM_INSET;
        int plotBottom = plotY + plotH;

        // 水平参考线
        graphics.fill(plotX, plotY, plotX + plotW, plotY + 1, GRAPH_GRID);
        graphics.fill(plotX, plotY + plotH / 2, plotX + plotW, plotY + plotH / 2 + 1, GRAPH_GRID);
        graphics.fill(plotX, plotBottom - 1, plotX + plotW, plotBottom, GRAPH_GRID);

        double[] inPeaks = menu.getInputPeaks();
        double[] outPeaks = menu.getOutputPeaks();
        double maxPeak = peakScale(inPeaks, outPeaks);

        if (maxPeak > 0.0) {
            drawArea(graphics, outPeaks, maxPeak, plotX, plotY, plotW, plotH, COLOR_OUT_FILL);
            drawArea(graphics, inPeaks, maxPeak, plotX, plotY, plotW, plotH, COLOR_IN_FILL);
            drawPolyline(graphics, outPeaks, maxPeak, plotX, plotY, plotW, plotH, COLOR_OUT_LINE);
            drawPolyline(graphics, inPeaks, maxPeak, plotX, plotY, plotW, plotH, COLOR_IN_LINE);
        }

        // 鼠标悬停准星与数据点
        int hovered = hoveredGraphIndex(mouseX, mouseY);
        if (hovered >= 0) {
            int cursorX = plotX + (int) Math.round(hovered * (plotW - 1.0) / (Controller.HISTORY_SECONDS - 1));
            graphics.fill(cursorX, plotY, cursorX + 1, plotBottom, GRAPH_CURSOR);
            if (maxPeak > 0.0) {
                int outY = valueToY(outPeaks[hovered], maxPeak, plotY, plotH);
                int inY = valueToY(inPeaks[hovered], maxPeak, plotY, plotH);
                graphics.fill(cursorX - 1, outY - 1, cursorX + 2, outY + 2, COLOR_OUT_LINE);
                graphics.fill(cursorX - 1, inY - 1, cursorX + 2, inY + 2, COLOR_IN_LINE);
            }
        }
    }

    private void renderIoGraphHeader(GuiGraphics graphics) {
        int gx = GRAPH_X;
        int gy = GRAPH_Y;
        // 图例色块与短标签
        graphics.fill(gx + 3, gy + 4, gx + 7, gy + 8, COLOR_IN_LINE);
        Component inLabel = Component.translatable("gui.ae2pr.battery_station.graph.legend_in");
        graphics.drawString(font, inLabel, gx + 9, gy + 2, COLOR_IN_LINE, false);

        int outStart = gx + 14 + font.width(inLabel);
        graphics.fill(outStart, gy + 4, outStart + 4, gy + 8, COLOR_OUT_LINE);
        Component outLabel = Component.translatable("gui.ae2pr.battery_station.graph.legend_out");
        graphics.drawString(font, outLabel, outStart + 6, gy + 2, COLOR_OUT_LINE, false);

        // 右上角峰值纵轴刻度
        double maxPeak = peakScale(menu.getInputPeaks(), menu.getOutputPeaks());
        String scale = maxPeak <= 0.0
                ? "0 AE/t"
                : AmountText.compact(Math.round(maxPeak), 5) + " AE/t";
        int scaleWidth = font.width(scale);
        graphics.drawString(font, scale, gx + GRAPH_W - 3 - scaleWidth, gy + 2, COLOR_SCALE, false);
    }

    private int hoveredGraphIndex(int mouseX, int mouseY) {
        int plotX = leftPos + GRAPH_X + PLOT_INSET_X;
        int plotY = topPos + GRAPH_Y + PLOT_TOP_OFFSET;
        int plotW = GRAPH_W - PLOT_INSET_X * 2;
        int plotH = graphHeight() - PLOT_TOP_OFFSET - PLOT_BOTTOM_INSET;
        if (mouseX < plotX || mouseX >= plotX + plotW || mouseY < plotY || mouseY >= plotY + plotH) {
            return -1;
        }
        double ratio = (mouseX - plotX) / (double) Math.max(1, plotW - 1);
        int index = (int) Math.round(ratio * (Controller.HISTORY_SECONDS - 1));
        return Math.max(0, Math.min(Controller.HISTORY_SECONDS - 1, index));
    }

    private static double peakScale(double[] inPeaks, double[] outPeaks) {
        double max = 0.0;
        for (double value : inPeaks) {
            if (value > max) {
                max = value;
            }
        }
        for (double value : outPeaks) {
            if (value > max) {
                max = value;
            }
        }
        return max;
    }

    private static void drawArea(
            GuiGraphics graphics,
            double[] samples,
            double maxPeak,
            int plotX,
            int plotY,
            int plotW,
            int plotH,
            int color) {
        int plotBottom = plotY + plotH;
        for (int px = 0; px < plotW; px++) {
            double value = sampleAt(samples, px, plotW);
            if (value <= 0.0) {
                continue;
            }
            int y = valueToY(value, maxPeak, plotY, plotH);
            if (y < plotBottom) {
                graphics.fill(plotX + px, y, plotX + px + 1, plotBottom, color);
            }
        }
    }

    private static void drawPolyline(
            GuiGraphics graphics,
            double[] samples,
            double maxPeak,
            int plotX,
            int plotY,
            int plotW,
            int plotH,
            int color) {
        int prevY = -1;
        for (int px = 0; px < plotW; px++) {
            double value = sampleAt(samples, px, plotW);
            int y = valueToY(value, maxPeak, plotY, plotH);
            if (prevY < 0) {
                if (value > 0.0) {
                    graphics.fill(plotX + px, y, plotX + px + 1, y + 1, color);
                }
            } else if (value > 0.0 || sampleAt(samples, px - 1, plotW) > 0.0) {
                int yMin = Math.min(prevY, y);
                int yMax = Math.max(prevY, y);
                graphics.fill(plotX + px, yMin, plotX + px + 1, yMax + 1, color);
            }
            prevY = y;
        }
    }

    private static double sampleAt(double[] samples, int px, int plotW) {
        if (samples.length == 0) {
            return 0.0;
        }
        double pos = px * (samples.length - 1.0) / Math.max(1, plotW - 1);
        int left = (int) Math.floor(pos);
        int right = Math.min(samples.length - 1, left + 1);
        double frac = pos - left;
        return samples[left] + (samples[right] - samples[left]) * frac;
    }

    private static int valueToY(double value, double maxPeak, int plotY, int plotH) {
        double normalized = maxPeak <= 0.0 ? 0.0 : Math.min(1.0, Math.max(0.0, value / maxPeak));
        return plotY + plotH - 1 - (int) Math.round(normalized * (plotH - 2));
    }
}
