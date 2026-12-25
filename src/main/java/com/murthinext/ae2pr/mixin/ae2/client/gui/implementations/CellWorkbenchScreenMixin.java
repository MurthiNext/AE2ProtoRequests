package com.murthinext.ae2pr.mixin.ae2.client.gui.implementations;

import appeng.client.gui.implementations.CellWorkbenchScreen;
import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AECheckbox;
import appeng.client.gui.widgets.AETextField;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.CellWorkbenchMenu;
import com.murthinext.ae2pr.item.cell.filter.AdvancedFilterCellItem;
import com.murthinext.ae2pr.item.dense_matter_cannon.MatterCannonConfig;
import com.murthinext.ae2pr.mixin.ae2.accessor.AEBaseMenuInvoker;
import com.murthinext.ae2pr.mixin.minecraft.accessor.SlotAccessor;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 扩展元件工作台界面，为高级过滤元件提供黑白名单输入框，并为物质炮提供精简标记槽与破坏方块开关面板。
 *
 * <ul>
 *     <li>{@code <init>}（RETURN）：初始化白名单、黑名单 {@link AETextField} 与物质炮破坏方块 {@link AECheckbox}。</li>
 *     <li>{@code updateBeforeRender}（TAIL）：根据工作台物品切换默认/高级过滤/物质炮三种布局，动态隐藏或复原配置槽、定位控件并同步状态。</li>
 *     <li>重写 {@code drawBG}：物质炮模式下在界面下方绘制仿 AE2 风格的内凹配置面板。</li>
 *     <li>重写 {@code drawFG}：高级过滤与物质炮模式下绘制对应的标题与提示文本。</li>
 * </ul>
 */
@Mixin(value = CellWorkbenchScreen.class, remap = false)
public abstract class CellWorkbenchScreenMixin extends UpgradeableScreen<CellWorkbenchMenu> {

    @Unique
    private static final int ae2pr$MODE_DEFAULT = 0;

    @Unique
    private static final int ae2pr$MODE_ADVANCED = 1;

    @Unique
    private static final int ae2pr$MODE_CANNON = 2;

    @Unique
    private static final int ae2pr$HIDDEN_POS = -9999;

    @Unique
    private static final int ae2pr$FIELD_WIDTH = 128;

    @Unique
    private static final int ae2pr$FIELD_X = 10;

    @Unique
    private static final int ae2pr$WHITELIST_Y = 44;

    @Unique
    private static final int ae2pr$BLACKLIST_Y = 82;

    @Unique
    private static final int ae2pr$CANNON_TITLE_X = 8;

    @Unique
    private static final int ae2pr$CANNON_TITLE_Y = 86;

    @Unique
    private static final int ae2pr$CANNON_PANEL_LEFT = 7;

    @Unique
    private static final int ae2pr$CANNON_PANEL_TOP = 97;

    @Unique
    private static final int ae2pr$CANNON_PANEL_RIGHT = 169;

    @Unique
    private static final int ae2pr$CANNON_PANEL_BOTTOM = 154;

    @Unique
    private static final int ae2pr$CANNON_CHECKBOX_X = 12;

    @Unique
    private static final int ae2pr$CANNON_CHECKBOX_Y = 104;

    @Unique
    private static final int ae2pr$AE2_PANEL_FILL = 0xFFADB0C4;

    @Unique
    private static final int ae2pr$AE2_PANEL_SHADOW = 0xFF696D88;

    @Unique
    private static final int ae2pr$AE2_PANEL_HIGHLIGHT = 0xFFF2F2F2;

    @Unique
    private AETextField ae2pr$whitelistField;

    @Unique
    private AETextField ae2pr$blacklistField;

    @Unique
    private AECheckbox ae2pr$blockDamageCheckbox;

    @Unique
    private int ae2pr$layoutMode = ae2pr$MODE_DEFAULT;

    @Unique
    private String ae2pr$observedWhite = "";

    @Unique
    private String ae2pr$observedBlack = "";

    @Unique
    private String ae2pr$sentWhite = "";

    @Unique
    private String ae2pr$sentBlack = "";

    public CellWorkbenchScreenMixin(
            CellWorkbenchMenu menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2pr$initWidgets(
            CellWorkbenchMenu menu, Inventory playerInventory, Component title, ScreenStyle style, CallbackInfo ci) {
        AETextField white = new AETextField(this.style, this.font, 0, 0, ae2pr$FIELD_WIDTH, 14);
        white.setMaxLength(256);
        white.setBordered(false);
        white.setVisible(false);
        white.setPlaceholder(Component.literal("minecraft:logs"));
        white.setResponder(this::ae2pr$onWhitelistChanged);
        this.ae2pr$whitelistField = white;

        AETextField black = new AETextField(this.style, this.font, 0, 0, ae2pr$FIELD_WIDTH, 14);
        black.setMaxLength(256);
        black.setBordered(false);
        black.setVisible(false);
        black.setPlaceholder(Component.literal("minecraft:planks"));
        black.setResponder(this::ae2pr$onBlacklistChanged);
        this.ae2pr$blacklistField = black;

        Component label = Component.translatable("gui.ae2pr.matter_cannon.config.block_damage");
        int checkboxWidth = this.font != null ? Math.min(150, 16 + this.font.width(label) + 4) : 150;
        AECheckbox checkbox = new AECheckbox(0, 0, checkboxWidth, 14, this.style, label);
        checkbox.visible = false;
        checkbox.setChangeListener(this::ae2pr$onBlockDamageToggled);
        this.ae2pr$blockDamageCheckbox = checkbox;
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"), remap = false)
    private void ae2pr$updateWidgets(CallbackInfo ci) {
        AETextField white = this.ae2pr$whitelistField;
        AETextField black = this.ae2pr$blacklistField;
        AECheckbox blockDamage = this.ae2pr$blockDamageCheckbox;
        if (white == null || black == null || blockDamage == null) {
            return;
        }

        // 窗口缩放会重建控件列表，按需补挂
        if (!this.children().contains(white)) {
            this.addRenderableWidget(white);
        }
        if (!this.children().contains(black)) {
            this.addRenderableWidget(black);
        }
        if (!this.children().contains(blockDamage)) {
            this.addRenderableWidget(blockDamage);
        }

        ItemStack cell = this.menu.getWorkbenchItem();
        int mode;
        if (cell.getItem() instanceof AdvancedFilterCellItem) {
            mode = ae2pr$MODE_ADVANCED;
        } else if (MatterCannonConfig.isEditableInWorkbench(cell)) {
            mode = ae2pr$MODE_CANNON;
        } else {
            mode = ae2pr$MODE_DEFAULT;
        }

        if (mode != this.ae2pr$layoutMode) {
            int previousMode = this.ae2pr$layoutMode;
            this.ae2pr$layoutMode = mode;
            if (previousMode == ae2pr$MODE_ADVANCED) {
                this.setSlotsHidden(SlotSemantics.CONFIG, false);
            } else if (previousMode == ae2pr$MODE_CANNON && mode == ae2pr$MODE_DEFAULT) {
                this.repositionSlots(SlotSemantics.CONFIG);
            }
            if (mode == ae2pr$MODE_ADVANCED) {
                this.setSlotsHidden(SlotSemantics.CONFIG, true);
            }
        }

        if (mode == ae2pr$MODE_CANNON) {
            ae2pr$hideLowerConfigSlots();
        }

        boolean advanced = mode == ae2pr$MODE_ADVANCED;
        boolean cannon = mode == ae2pr$MODE_CANNON;

        white.setVisible(advanced);
        black.setVisible(advanced);
        blockDamage.visible = cannon;

        if (advanced) {
            white.setX(this.getGuiLeft() + ae2pr$FIELD_X + 2);
            white.setY(this.getGuiTop() + ae2pr$WHITELIST_Y + 2);
            black.setX(this.getGuiLeft() + ae2pr$FIELD_X + 2);
            black.setY(this.getGuiTop() + ae2pr$BLACKLIST_Y + 2);

            ae2pr$adopt(cell, white, black);
            int normalColor = this.style.getColor(PaletteColor.TEXTFIELD_TEXT).toARGB();
            int errorColor = this.style.getColor(PaletteColor.TEXTFIELD_ERROR).toARGB();
            white.setTextColor(AdvancedFilterCellItem.isValid(white.getValue()) ? normalColor : errorColor);
            black.setTextColor(AdvancedFilterCellItem.isValid(black.getValue()) ? normalColor : errorColor);
        } else if (cannon) {
            blockDamage.setX(this.getGuiLeft() + ae2pr$CANNON_CHECKBOX_X);
            blockDamage.setY(this.getGuiTop() + ae2pr$CANNON_CHECKBOX_Y);
            boolean configAllowed = ae2pr$isCannonConfigAllowingBlockDamage(cell);
            blockDamage.active = configAllowed;
            blockDamage.setSelected(configAllowed && MatterCannonConfig.isBlockDamageEnabled(cell));
        }
    }

    @Unique
    private void ae2pr$hideLowerConfigSlots() {
        List<Slot> configSlots = this.menu.getSlots(SlotSemantics.CONFIG);
        if (configSlots.size() > MatterCannonConfig.WORKBENCH_PARTITION_SLOTS
                && configSlots.get(MatterCannonConfig.WORKBENCH_PARTITION_SLOTS).x != ae2pr$HIDDEN_POS) {
            for (int i = MatterCannonConfig.WORKBENCH_PARTITION_SLOTS; i < configSlots.size(); i++) {
                SlotAccessor slot = (SlotAccessor) configSlots.get(i);
                slot.ae2pr$setX(ae2pr$HIDDEN_POS);
                slot.ae2pr$setY(ae2pr$HIDDEN_POS);
            }
        }
    }

    @Unique
    private boolean ae2pr$isCannonConfigAllowingBlockDamage(ItemStack cell) {
        if (this.menu instanceof MatterCannonConfig.WorkbenchMenuAccess access) {
            return access.ae2pr$isCannonConfigAllowingBlockDamage();
        }
        return MatterCannonConfig.isServerConfigAllowingBlockDamage(cell);
    }

    // 仅当元件 NBT 相对上次观测发生变化时才回填，避免服务端回显滞后覆盖玩家输入
    @Unique
    private void ae2pr$adopt(ItemStack cell, AETextField white, AETextField black) {
        String whiteValue = AdvancedFilterCellItem.getWhitelist(cell);
        String blackValue = AdvancedFilterCellItem.getBlacklist(cell);

        if (!whiteValue.equals(this.ae2pr$observedWhite)) {
            this.ae2pr$observedWhite = whiteValue;
            if (!white.isFocused() && !white.getValue().equals(whiteValue)) {
                this.ae2pr$sentWhite = whiteValue;
                white.setValue(whiteValue);
            }
        }

        if (!blackValue.equals(this.ae2pr$observedBlack)) {
            this.ae2pr$observedBlack = blackValue;
            if (!black.isFocused() && !black.getValue().equals(blackValue)) {
                this.ae2pr$sentBlack = blackValue;
                black.setValue(blackValue);
            }
        }
    }

    @Unique
    private void ae2pr$onWhitelistChanged(String text) {
        if (text.equals(this.ae2pr$sentWhite)) {
            return;
        }
        this.ae2pr$sentWhite = text;
        ae2pr$send(AdvancedFilterCellItem.ACTION_SET_WHITELIST, text);
    }

    @Unique
    private void ae2pr$onBlacklistChanged(String text) {
        if (text.equals(this.ae2pr$sentBlack)) {
            return;
        }
        this.ae2pr$sentBlack = text;
        ae2pr$send(AdvancedFilterCellItem.ACTION_SET_BLACKLIST, text);
    }

    @Unique
    private void ae2pr$onBlockDamageToggled() {
        AECheckbox checkbox = this.ae2pr$blockDamageCheckbox;
        if (checkbox == null || !checkbox.active) {
            return;
        }
        ae2pr$send(MatterCannonConfig.ACTION_SET_BLOCK_DAMAGE, checkbox.isSelected());
    }

    @Unique
    private void ae2pr$send(String action, Object value) {
        if (this.menu instanceof AEBaseMenuInvoker invoker) {
            invoker.ae2pr$sendClientAction(action, value);
        }
    }

    @Override
    public void drawBG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(guiGraphics, offsetX, offsetY, mouseX, mouseY, partialTicks);
        if (this.ae2pr$layoutMode != ae2pr$MODE_CANNON) {
            return;
        }

        int x0 = offsetX + ae2pr$CANNON_PANEL_LEFT;
        int y0 = offsetY + ae2pr$CANNON_PANEL_TOP;
        int x1 = offsetX + ae2pr$CANNON_PANEL_RIGHT;
        int y1 = offsetY + ae2pr$CANNON_PANEL_BOTTOM;

        // 仿 AE2 原生内凹容器：顶部 2px 深色阴影 + 左/右/底 1px 亮边 + 蓝灰底色
        guiGraphics.fill(x0 + 1, y0 + 2, x1 - 1, y1 - 1, ae2pr$AE2_PANEL_FILL);
        guiGraphics.fill(x0 + 1, y0, x1 - 1, y0 + 2, ae2pr$AE2_PANEL_SHADOW);
        guiGraphics.fill(x0, y0, x0 + 1, y1, ae2pr$AE2_PANEL_HIGHLIGHT);
        guiGraphics.fill(x1 - 1, y0, x1, y1, ae2pr$AE2_PANEL_HIGHLIGHT);
        guiGraphics.fill(x0, y1 - 1, x1, y1, ae2pr$AE2_PANEL_HIGHLIGHT);
    }

    @Override
    public void drawFG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(guiGraphics, offsetX, offsetY, mouseX, mouseY);
        int color = this.style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
        if (this.ae2pr$layoutMode == ae2pr$MODE_ADVANCED) {
            guiGraphics.drawString(
                    font,
                    Component.translatable("gui.ae2pr.advanced_filter_cell.whitelist"),
                    ae2pr$FIELD_X,
                    ae2pr$WHITELIST_Y - 10,
                    color,
                    false);
            guiGraphics.drawString(
                    font,
                    Component.translatable("gui.ae2pr.advanced_filter_cell.blacklist"),
                    ae2pr$FIELD_X,
                    ae2pr$BLACKLIST_Y - 10,
                    color,
                    false);
            guiGraphics.drawString(
                    font,
                    Component.translatable("gui.ae2pr.advanced_filter_cell.hint"),
                    ae2pr$FIELD_X,
                    112,
                    0xFF808080,
                    false);
        } else if (this.ae2pr$layoutMode == ae2pr$MODE_CANNON) {
            guiGraphics.drawString(
                    font,
                    Component.translatable("gui.ae2pr.matter_cannon.config.title"),
                    ae2pr$CANNON_TITLE_X,
                    ae2pr$CANNON_TITLE_Y,
                    color,
                    false);
        }
    }
}
