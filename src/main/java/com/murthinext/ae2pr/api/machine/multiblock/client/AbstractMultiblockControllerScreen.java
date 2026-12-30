package com.murthinext.ae2pr.api.machine.multiblock.client;

import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.MachineStat;
import com.murthinext.ae2pr.api.machine.MachineStats;
import com.murthinext.ae2pr.api.machine.client.AbstractMachineScreen;
import com.murthinext.ae2pr.api.machine.client.CustomIngredientSource;
import com.murthinext.ae2pr.api.machine.client.GuiTextures;
import com.murthinext.ae2pr.api.machine.client.MachineStyleHook;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerMenu;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.upgrade.UpgradeKind;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.nextui.client.GuiFluids;
import com.murthinext.nextui.client.GuiSidebar;
import com.murthinext.nextui.client.GuiTheme;
import com.murthinext.nextui.client.GuiTooltips;
import com.murthinext.nextui.client.IconButton;
import com.murthinext.nextui.client.TabButton;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractMultiblockControllerScreen<M extends AbstractMultiblockControllerMenu<?>>
        extends AbstractMachineScreen<M> implements CustomIngredientSource {

    protected static final int TEXT_X = 7;
    protected static final int LABEL_STEP = 11;
    protected static final int STATUS_Y = 30;
    protected static final int CHANNEL_Y = STATUS_Y + LABEL_STEP;
    protected static final int POWER_Y = CHANNEL_Y + LABEL_STEP;
    private static final int PARALLEL_Y = POWER_Y + LABEL_STEP;
    private static final int JOB_Y = PARALLEL_Y + LABEL_STEP;
    private static final int JOB_ITEM_X = 7;
    private static final int JOB_ITEM_Y = JOB_Y + 11;
    private static final int JOB_TEXT_X = 27;
    private static final int JOB_TEXT_Y = JOB_ITEM_Y + 4;
    private static final int ERROR_Y = JOB_ITEM_Y + 18;
    protected static final int EXTRA_Y = ERROR_Y + LABEL_STEP;
    private static final int JOB_TAIL_GAP = 4;
    private static final double JOB_NAME_SCROLL_SPEED = 12.0D;
    private static final int JOB_NAME_SCROLL_GAP = 24;
    private static final int TAB_Y = 1 - TabButton.SIZE;
    protected static final int DATA_Y = 30;
    protected static final int DATA_STEP = 11;

    protected static final int COLOR_OK = 0x55FF55;
    protected static final int COLOR_FAIL = 0xFF5555;
    protected static final int COLOR_RUNNING = 0xFFD060;
    protected static final int COLOR_PAUSED = 0xFFDE00;
    protected static final int COLOR_INFO = 0xACE9FF;
    protected static final int COLOR_GRAY = 0x7A8794;
    private static final int SWITCH_MARGIN = 24;
    private boolean dataPage;

    @Nullable
    private MultiblockWorkSwitchButton workSwitchButton;

    protected AbstractMultiblockControllerScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageHeight += menu.inventoryLayout().y() - PlayerInventoryLayout.STANDARD.y();
    }

    @Override
    protected PlayerInventoryLayout playerInventoryLayout() {
        return menu.inventoryLayout();
    }

    @Override
    protected int minimumLeftMargin() {
        return SWITCH_MARGIN;
    }

    @Override
    protected void init() {
        super.init();
        Rect2i tabs = tabArea();
        addRenderableWidget(new TabButton(
                tabs.getX(),
                tabs.getY(),
                GuiTextures.TAB_HOME,
                Component.translatable("gui.ae2pr.multiblock.tab.home"),
                theme().accent(),
                () -> !dataPage,
                () -> dataPage = false));
        addRenderableWidget(new TabButton(
                tabs.getX() + TabButton.SIZE,
                tabs.getY(),
                GuiTextures.TAB_DATA,
                Component.translatable("gui.ae2pr.multiblock.tab.data"),
                theme().accent(),
                () -> dataPage,
                () -> dataPage = true));
        GuiSidebar sidebar = workSwitchSidebar();
        workSwitchButton = new MultiblockWorkSwitchButton(
                sidebar.cellX(), sidebar.cellY(0), menu::isWorkPaused, menu::isPauseAfterRound, this::clickWorkSwitch);
        addRenderableWidget(workSwitchButton);
    }

    private void clickWorkSwitch(boolean delayed) {
        if (minecraft == null || minecraft.gameMode == null) {
            return;
        }
        minecraft.gameMode.handleInventoryButtonClick(
                menu.containerId,
                delayed
                        ? AbstractMultiblockControllerMenu.BUTTON_WORK_SWITCH_DELAYED
                        : AbstractMultiblockControllerMenu.BUTTON_WORK_SWITCH);
    }

    public boolean isDataPage() {
        return dataPage;
    }

    @Override
    protected int topExtension() {
        return -TAB_Y;
    }

    @Override
    public List<Rect2i> getGuiExtraAreas() {
        List<Rect2i> areas = new ArrayList<>(super.getGuiExtraAreas());
        areas.add(tabArea());
        areas.add(workSwitchSidebar().bounds());
        return areas;
    }

    private Rect2i tabArea() {
        return new Rect2i(leftPos, topPos + TAB_Y, TabButton.SIZE * 2, TabButton.SIZE);
    }

    private GuiSidebar workSwitchSidebar() {
        return new GuiSidebar(toolbar().x(), topPos + imageHeight - IconButton.SIZE - 4, 1);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        workSwitchSidebar().draw(graphics);
    }

    @Override
    protected boolean renderToolbarTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (super.renderToolbarTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        return workSwitchButton != null && workSwitchButton.renderTooltipIfTarget(graphics, font, mouseX, mouseY);
    }

    @Override
    protected ResourceLocation guidePage() {
        return MachineStyleHook.of(menu.definition()).guidePage();
    }

    @Override
    @Nullable
    protected ItemLike upgradeMachine() {
        return menu.definition().hasUpgradesTab() ? menu.definition().block() : null;
    }

    @Override
    protected boolean hasBaseUpgradeSlot() {
        return menu.definition().hasUpgradesTab();
    }

    @Override
    protected GuiTheme theme() {
        return MachineStyleHook.of(menu.definition()).theme();
    }

    @Nullable
    protected Component errorText() {
        AbstractMultiblockControllerBlockEntity.Error error = menu.getError();
        return error == AbstractMultiblockControllerBlockEntity.Error.NONE ? null : errorText(error);
    }

    protected Component errorText(AbstractMultiblockControllerBlockEntity.Error error) {
        return Component.translatable("gui.ae2pr.multiblock.error." + error.key());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (dataPage) {
            renderDataLabels(graphics);
            return;
        }
        renderHomeLabels(graphics, mouseX, mouseY);
    }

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
                font, powerText(), TEXT_X, POWER_Y, menu.isNetworkConnected() ? COLOR_INFO : COLOR_GRAY, false);
        graphics.drawString(
                font,
                Component.translatable("gui.ae2pr.multiblock.parallel", AmountText.exact(menu.getMaxParallel())),
                TEXT_X,
                PARALLEL_Y,
                COLOR_INFO,
                false);
        graphics.drawString(font, statusText(), TEXT_X, JOB_Y, jobColor(), false);
        Component error = errorText();
        if (error != null) {
            graphics.drawString(font, error, TEXT_X, ERROR_Y, COLOR_FAIL, false);
        }
        renderJob(graphics);
        renderExtraLabels(graphics, mouseX, mouseY);
    }

    protected void renderExtraLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    protected void renderDataLabels(GuiGraphics graphics) {
        MachineStats stats = menu.getMachineStats();
        if (stats == null && !menu.definition().isAllDataDisabled()) {
            graphics.drawString(
                    font,
                    Component.translatable("gui.ae2pr.multiblock.data.waiting"),
                    TEXT_X,
                    DATA_Y,
                    COLOR_GRAY,
                    false);
            return;
        }
        DataStat[] rows = DataStat.values();
        for (int row = 0; row < rows.length; row++) {
            DataStat stat = rows[row];
            boolean disabled = menu.definition().isDataDisabled(stat);
            graphics.drawString(
                    font,
                    dataText(stats, stat, disabled),
                    TEXT_X,
                    DATA_Y + row * DATA_STEP,
                    disabled ? COLOR_GRAY : COLOR_INFO,
                    false);
        }
    }

    private Component dataText(@Nullable MachineStats stats, DataStat stat, boolean disabled) {
        String value = disabled
                ? Component.translatable("gui.ae2pr.multiblock.data.not_applicable")
                        .getString()
                : formatStat(stats.stat(stat).value(), stat.isMultiplier());
        return Component.translatable("gui.ae2pr.multiblock.data." + stat.key(), value);
    }

    private static String formatStat(double value, boolean multiplier) {
        return AmountText.stat(value) + (multiplier ? "×" : "");
    }

    protected boolean renderDataTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineStats stats = menu.getMachineStats();
        if (stats == null && !menu.definition().isAllDataDisabled()) {
            return false;
        }
        DataStat[] rows = DataStat.values();
        for (int row = 0; row < rows.length; row++) {
            DataStat stat = rows[row];
            boolean disabled = menu.definition().isDataDisabled(stat);
            Component text = dataText(stats, stat, disabled);
            if (!isHovering(TEXT_X, DATA_Y + row * DATA_STEP, font.width(text), font.lineHeight, mouseX, mouseY)) {
                continue;
            }
            if (disabled) {
                Component description = menu.definition().disabledDataDescription(stat);
                if (description == null) {
                    description = Component.translatable("gui.ae2pr.multiblock.data.not_applicable.desc");
                }
                GuiTooltips.render(graphics, font, List.of(text, description), mouseX, mouseY);
                return true;
            }
            List<Component> lines = new ArrayList<>();
            lines.add(text);
            for (MachineStat.Source source : stats.stat(stat).sources()) {
                String before = formatStat(source.before(), stat.isMultiplier());
                String after = formatStat(source.after(), stat.isMultiplier());
                lines.add(
                        source.before() == source.after()
                                ? Component.translatable("gui.ae2pr.multiblock.data.source.value", source.name(), after)
                                : Component.translatable(
                                        "gui.ae2pr.multiblock.data.source.change", source.name(), before, after));
            }
            GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        Slot hovered = getSlotUnderMouse();
        if (hovered != null && hovered.getItem() == stack && menu.isMachineUpgradeSlot(hovered)) {
            UpgradeKind kind = UpgradeKind.of(stack);
            if (kind != null && menu.definition().isUpgradeDisabled(kind)) {
                lines = new ArrayList<>(lines);
                lines.add(Component.translatable("gui.ae2pr.multiblock.upgrade.not_applicable")
                        .withStyle(ChatFormatting.RED));
            }
        }
        return lines;
    }

    private void renderJob(GuiGraphics graphics) {
        int duration = menu.getJobDuration();
        if (duration <= 0) {
            return;
        }
        Component name;
        Component amount;
        ItemStack output = menu.getJobItem();
        if (!output.isEmpty()) {
            graphics.renderItem(output, JOB_ITEM_X, JOB_ITEM_Y);
            name = output.getHoverName();
            amount = Component.translatable("gui.ae2pr.amount.count", AmountText.exact(output.getCount()));
        } else {
            FluidStack fluid = menu.getJobFluid();
            if (fluid.isEmpty()) {
                return;
            }
            GuiFluids.drawIcon(graphics, fluid, JOB_ITEM_X, JOB_ITEM_Y);
            name = fluid.getDisplayName();
            amount = Component.translatable("gui.ae2pr.unit.mb", AmountText.exact(fluid.getAmount()));
        }
        Component tail = amount.copy()
                .append(Component.translatable(
                        "gui.ae2pr.multiblock.job.time",
                        AmountText.exact(menu.getJobElapsed()),
                        AmountText.exact(duration)));
        int tailX = imageWidth - 2 - font.width(tail);
        renderJobName(graphics, name.getString(), tailX - JOB_TAIL_GAP - JOB_TEXT_X);
        graphics.drawString(font, tail, tailX, JOB_TEXT_Y, COLOR_RUNNING, false);
    }

    private void renderJobName(GuiGraphics graphics, String name, int maxWidth) {
        if (maxWidth <= 0) {
            return;
        }
        int width = font.width(name);
        if (width <= maxWidth) {
            graphics.drawString(font, name, JOB_TEXT_X, JOB_TEXT_Y, COLOR_RUNNING, false);
            return;
        }
        int cycle = width + JOB_NAME_SCROLL_GAP;
        int shift = (int) (Util.getMillis() * JOB_NAME_SCROLL_SPEED / 1000.0D % cycle);
        // 绘制使用局部坐标，裁剪使用屏幕绝对坐标。
        graphics.flush();
        graphics.enableScissor(
                leftPos + JOB_TEXT_X,
                topPos + JOB_TEXT_Y,
                leftPos + JOB_TEXT_X + maxWidth,
                topPos + JOB_TEXT_Y + font.lineHeight);
        graphics.drawString(font, name, JOB_TEXT_X - shift, JOB_TEXT_Y, COLOR_RUNNING, false);
        graphics.drawString(font, name, JOB_TEXT_X - shift + cycle, JOB_TEXT_Y, COLOR_RUNNING, false);
        graphics.flush();
        graphics.disableScissor();
    }

    private Component powerText() {
        if (!menu.isNetworkConnected()) {
            return Component.translatable("gui.ae2pr.multiblock.network.disconnected");
        }
        return Component.translatable(
                "gui.ae2pr.multiblock.power.stored",
                AmountText.compact(
                        Math.round(MathUtils.clamp(menu.getNetworkStoredPower(), 0.0D, (double) Long.MAX_VALUE)), 5));
    }

    private Component statusText() {
        return Component.translatable(statusKey());
    }

    private String statusKey() {
        return switch (menu.getDisplayState()) {
            case RUNNING -> "gui.ae2pr.multiblock.status.running";
            case PAUSED -> "gui.ae2pr.multiblock.status.paused";
            case IDLE -> "gui.ae2pr.multiblock.status.idle";
        };
    }

    private int jobColor() {
        return switch (menu.getDisplayState()) {
            case RUNNING -> COLOR_RUNNING;
            case PAUSED -> COLOR_PAUSED;
            case IDLE -> COLOR_GRAY;
        };
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (super.renderCustomTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        if (dataPage) {
            return renderDataTooltip(graphics, mouseX, mouseY);
        }
        if (renderChannelTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        if (jobItemArea().contains(mouseX, mouseY)) {
            ItemStack item = menu.getJobItem();
            if (!item.isEmpty()) {
                graphics.renderTooltip(
                        font, Screen.getTooltipFromItem(minecraft, item), item.getTooltipImage(), item, mouseX, mouseY);
                return true;
            }
            FluidStack fluid = menu.getJobFluid();
            if (!fluid.isEmpty()) {
                GuiTooltips.render(
                        graphics,
                        font,
                        List.of(
                                fluid.getDisplayName(),
                                Component.translatable("gui.ae2pr.unit.mb", AmountText.exact(fluid.getAmount()))),
                        mouseX,
                        mouseY);
                return true;
            }
        }
        return false;
    }

    protected boolean renderChannelTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isHovering(
                TEXT_X, CHANNEL_Y, font.width(menu.getChannelSupply().text()), font.lineHeight, mouseX, mouseY)) {
            return false;
        }
        int capacity = menu.getChannelCapacity();
        GuiTooltips.render(
                graphics,
                font,
                List.of(
                        Component.translatable(
                                "gui.ae2pr.multiblock.channels.allocated",
                                AmountText.exact(menu.getAllocatedChannels())),
                        Component.translatable(
                                "gui.ae2pr.multiblock.channels.required", AmountText.exact(menu.getRequiredChannels())),
                        capacity == 0
                                ? Component.translatable("gui.ae2pr.multiblock.channels.no_hatch")
                                : Component.translatable(
                                        "gui.ae2pr.multiblock.channels.limit", AmountText.exact(capacity))),
                mouseX,
                mouseY);
        return true;
    }

    @Override
    public List<Area> getCustomAreas() {
        if (dataPage) {
            return List.of();
        }
        ItemStack item = menu.getJobItem();
        if (!item.isEmpty()) {
            return List.of(Area.ofItem(item, jobItemArea()));
        }
        FluidStack fluid = menu.getJobFluid();
        if (!fluid.isEmpty()) {
            return List.of(Area.ofFluid(fluid, jobItemArea()));
        }
        return List.of();
    }

    public Rect2i jobItemArea() {
        return new Rect2i(leftPos + JOB_ITEM_X - 1, topPos + JOB_ITEM_Y - 1, 18, 18);
    }

    // 界面局部坐标，供配方查看器注册点击区域。
    public Rect2i jobStatusArea() {
        if (font == null) {
            return new Rect2i(TEXT_X, JOB_Y, 0, 0);
        }
        return new Rect2i(TEXT_X, JOB_Y, font.width(statusText()), font.lineHeight);
    }
}
