package com.murthinext.ae2pr.api.machine.client;

import appeng.api.upgrades.Upgrades;
import appeng.core.localization.GuiText;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.nextui.client.ContainerChrome;
import com.murthinext.nextui.client.GuiExtraAreas;
import com.murthinext.nextui.client.GuiSidebar;
import com.murthinext.nextui.client.GuiSlots;
import com.murthinext.nextui.client.GuiTheme;
import com.murthinext.nextui.client.GuiTooltips;
import com.murthinext.nextui.client.IconButton;
import com.murthinext.nextui.layout.PlayerInventoryLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractMachineScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M>
        implements GuiExtraAreas {

    private static final int TOOLBAR_X = -22;
    private static final int SIDEBAR_Y = 2;
    private static final int BOTTOM_SIDEBAR_MARGIN = 4;
    private static final int SWITCH_LEFT_MARGIN = 24;
    private static final int UPGRADE_PANEL_GAP = 2;
    private static final int BASE_PANEL_GAP = 4;
    private static final int UPGRADE_SLOTS = 4;

    protected static final int ARROW_WIDTH = 10;
    protected static final int ARROW_HEIGHT = 12;

    private static final ResourceLocation ARROW_ITEM_DOWN = texture("components/arrow_item_down");
    private static final ResourceLocation ARROW_ITEM_UP = texture("components/arrow_item_up");
    private static final ResourceLocation ARROW_FLUID_DOWN = texture("components/arrow_fluid_down");
    private static final ResourceLocation ARROW_FLUID_UP = texture("components/arrow_fluid_up");

    public enum ArrowKind {
        ITEM_DOWN(ARROW_ITEM_DOWN),
        ITEM_UP(ARROW_ITEM_UP),
        FLUID_DOWN(ARROW_FLUID_DOWN),
        FLUID_UP(ARROW_FLUID_UP);

        private final ResourceLocation texture;

        ArrowKind(ResourceLocation texture) {
            this.texture = texture;
        }
    }

    @Nullable
    private GuideButton guideButton;

    @Nullable
    private WorkSwitchButton workSwitchButton;

    protected AbstractMachineScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = ContainerChrome.DEFAULT_WIDTH;
        this.imageHeight = ContainerChrome.DEFAULT_HEIGHT;
    }

    protected static ResourceLocation texture(String path) {
        return Ids.of("textures/gui/" + path + ".png");
    }

    protected abstract ResourceLocation guidePage();

    @Nullable
    protected ItemLike upgradeMachine() {
        return null;
    }

    protected boolean hasBaseUpgradeSlot() {
        return false;
    }

    protected boolean hasWorkSwitch() {
        return false;
    }

    protected boolean isWorkPaused() {
        return false;
    }

    protected boolean isPauseAfterRound() {
        return false;
    }

    protected void onPressWorkSwitch(boolean delayed) {}

    protected int bottomLeftExtraButtons() {
        return 0;
    }

    protected int bottomRightButtons() {
        return 0;
    }

    @Override
    public List<Rect2i> getGuiExtraAreas() {
        List<Rect2i> areas = new ArrayList<>(5);
        areas.add(toolbar().bounds());
        if (bottomLeftButtonCount() > 0) {
            areas.add(bottomLeftSidebar().bounds());
        }
        if (bottomRightButtons() > 0) {
            areas.add(bottomRightSidebar().bounds());
        }
        if (upgradeMachine() != null) {
            if (hasBaseUpgradeSlot()) {
                areas.add(baseUpgradePanel().bounds());
            }
            areas.add(upgradePanel().bounds());
        }
        return areas;
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return !isInExtraArea(mouseX, mouseY) && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button);
    }

    protected GuiSidebar toolbar() {
        return new GuiSidebar(leftPos + TOOLBAR_X, topPos + SIDEBAR_Y, toolbarButtons());
    }

    protected int bottomLeftButtonCount() {
        return bottomLeftExtraButtons() + (hasWorkSwitch() ? 1 : 0);
    }

    protected GuiSidebar bottomLeftSidebar() {
        int rows = bottomLeftButtonCount();
        int step = IconButton.SIZE + 2;
        int y = topPos + imageHeight - IconButton.SIZE - BOTTOM_SIDEBAR_MARGIN - Math.max(0, rows - 1) * step;
        return new GuiSidebar(leftPos + TOOLBAR_X, y, rows);
    }

    protected GuiSidebar bottomRightSidebar() {
        int rows = bottomRightButtons();
        int step = IconButton.SIZE + 2;
        int y = topPos + imageHeight - IconButton.SIZE - BOTTOM_SIDEBAR_MARGIN - Math.max(0, rows - 1) * step;
        return new GuiSidebar(leftPos + imageWidth + UPGRADE_PANEL_GAP, y, rows);
    }

    private GuiSidebar baseUpgradePanel() {
        return new GuiSidebar(leftPos + imageWidth + UPGRADE_PANEL_GAP, topPos + SIDEBAR_Y, 1);
    }

    protected int upgradeSlots() {
        return UPGRADE_SLOTS;
    }

    private GuiSidebar upgradePanel() {
        int y = hasBaseUpgradeSlot()
                ? topPos + SIDEBAR_Y + baseUpgradePanel().bounds().getHeight() + BASE_PANEL_GAP
                : topPos + SIDEBAR_Y;
        return new GuiSidebar(leftPos + imageWidth + UPGRADE_PANEL_GAP, y, upgradeSlots());
    }

    protected GuiTheme theme() {
        return GuiTheme.DEFAULT;
    }

    protected int topExtension() {
        return 0;
    }

    protected int minimumLeftMargin() {
        return bottomLeftButtonCount() > 0 ? SWITCH_LEFT_MARGIN : 0;
    }

    @Override
    protected void init() {
        super.init();
        leftPos = Math.max(leftPos, Math.min(minimumLeftMargin(), width - imageWidth));
        topPos += topExtension() / 2;
        GuiSidebar toolbar = toolbar();
        guideButton = new GuideButton(toolbar.cellX(), toolbar.cellY(0), () -> GuideOpenerHook.open(guidePage()));
        addRenderableWidget(guideButton);
        if (hasWorkSwitch()) {
            GuiSidebar bottomLeft = bottomLeftSidebar();
            int row = bottomLeftExtraButtons();
            workSwitchButton = new WorkSwitchButton(
                    bottomLeft.cellX(),
                    bottomLeft.cellY(row),
                    this::isWorkPaused,
                    this::isPauseAfterRound,
                    this::onPressWorkSwitch);
            addRenderableWidget(workSwitchButton);
        } else {
            workSwitchButton = null;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    protected PlayerInventoryLayout playerInventoryLayout() {
        return PlayerInventoryLayout.STANDARD;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ContainerChrome.drawBackground(
                graphics, leftPos, topPos, imageWidth, imageHeight, playerInventoryLayout(), theme());
        toolbar().draw(graphics);
        if (bottomLeftButtonCount() > 0) {
            bottomLeftSidebar().draw(graphics);
        }
        if (bottomRightButtons() > 0) {
            bottomRightSidebar().draw(graphics);
        }
        if (upgradeMachine() != null) {
            renderUpgradeSlots(graphics);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ContainerChrome.drawTitle(graphics, font, title, theme());
    }

    protected void drawSlot(GuiGraphics graphics, int x, int y) {
        GuiSlots.draw(graphics, x, y);
    }

    protected void drawArrow(GuiGraphics graphics, int x, int y, ArrowKind kind) {
        graphics.blit(kind.texture, x, y, 0, 0.0F, 0.0F, ARROW_WIDTH, ARROW_HEIGHT, ARROW_WIDTH, ARROW_HEIGHT);
    }

    protected int toolbarButtons() {
        return 1;
    }

    protected void renderUpgradeSlots(GuiGraphics graphics) {
        if (hasBaseUpgradeSlot()) {
            GuiSidebar basePanel = baseUpgradePanel();
            basePanel.draw(graphics);
            int x = basePanel.cellX() + 1;
            int y = basePanel.cellY(0) + 1;
            drawSlot(graphics, x, y);
            Slot slot = slotAt(x - leftPos, y - topPos);
            if (slot == null || slot.getItem().isEmpty()) {
                GuiTextures.watermark(graphics, GuiTextures.BASE_UPGRADE_WATERMARK, x, y);
            }
        }
        GuiSidebar panel = upgradePanel();
        panel.draw(graphics);
        int slots = upgradeSlots();
        for (int i = 0; i < slots; i++) {
            int x = panel.cellX() + 1;
            int y = panel.cellY(i) + 1;
            drawSlot(graphics, x, y);
            Slot slot = slotAt(x - leftPos, y - topPos);
            if (slot == null || slot.getItem().isEmpty()) {
                GuiTextures.watermark(graphics, GuiTextures.UPGRADE_WATERMARK, x, y);
            }
        }
    }

    @Nullable
    private Slot slotAt(int localX, int localY) {
        for (Slot slot : menu.slots) {
            if (slot.x == localX && slot.y == localY) {
                return slot;
            }
        }
        return null;
    }

    protected boolean renderToolbarTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (guideButton != null && guideButton.renderTooltipIfTarget(graphics, font, mouseX, mouseY)) {
            return true;
        }
        return workSwitchButton != null && workSwitchButton.renderTooltipIfTarget(graphics, font, mouseX, mouseY);
    }

    protected boolean renderUpgradeTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        ItemLike machine = upgradeMachine();
        if (machine == null) {
            return false;
        }
        Slot slot = getSlotUnderMouse();
        if (slot != null && !slot.getItem().isEmpty()) {
            return false;
        }
        if (hasBaseUpgradeSlot() && GuiExtraAreas.contains(baseUpgradePanel().bounds(), mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.ae2pr.multiblock.base_upgrade.title"));
            lines.add(Component.translatable("gui.ae2pr.multiblock.base_upgrade.hint"));
            for (ItemLike card : BaseUpgradeCard.Registry.all()) {
                lines.add(Component.literal(" - ").append(card.asItem().getDescription()));
            }
            GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
            return true;
        }
        if (!GuiExtraAreas.contains(upgradePanel().bounds(), mouseX, mouseY)) {
            return false;
        }
        List<Component> lines = new ArrayList<>(Upgrades.getTooltipLinesForMachine(machine));
        if (lines.isEmpty()) {
            return false;
        }
        lines.add(0, GuiText.CompatibleUpgrades.text());
        GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
        return true;
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (renderCustomTooltip(graphics, mouseX, mouseY)) {
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    // 供子类追加自定义提示，返回 true 表示已处理
    protected boolean renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        return renderToolbarTooltip(graphics, mouseX, mouseY) || renderUpgradeTooltip(graphics, mouseX, mouseY);
    }
}
