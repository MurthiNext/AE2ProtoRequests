package com.murthinext.ae2pr.machine.geo_prospector;

import com.murthinext.ae2pr.api.machine.client.GuiTextures;
import com.murthinext.ae2pr.api.machine.singleblock.client.AbstractSingleblockMachineScreen;
import com.murthinext.ae2pr.api.mining.MiningEngineHook;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.nextui.client.GuiProgressBar;
import com.murthinext.nextui.client.GuiSidebar;
import com.murthinext.nextui.client.GuiTooltips;
import com.murthinext.nextui.client.IconButton;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

final class Screen extends AbstractSingleblockMachineScreen<Menu> {

    private static final int TARGET_X = 32;
    private static final int TARGET_Y = 62;
    private static final int TARGET_SIZE = 16;

    private static final int ARROW_X = 53;
    private static final int ARROW_Y = 65;

    private static final GuiProgressBar PROGRESS_ARROW = new GuiProgressBar(
            texture("components/progress_arrow_right"),
            39,
            20,
            new GuiProgressBar.Region(0, 0, 39, 10),
            new GuiProgressBar.Region(0, 10, 39, 10),
            GuiProgressBar.Direction.RIGHT);

    @Nullable
    private IconButton rescanButton;

    @Nullable
    private IconButton redstoneButton;

    Screen(Menu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected boolean hasWorkSwitch() {
        return true;
    }

    @Override
    protected boolean isWorkPaused() {
        Controller machine = menu.getMachine();
        return machine != null && machine.isWorkPaused();
    }

    @Override
    protected boolean isPauseAfterRound() {
        Controller machine = menu.getMachine();
        return machine != null && machine.isPauseAfterRound();
    }

    @Override
    protected void onPressWorkSwitch(boolean delayed) {
        pressControlButton(delayed ? Controller.BUTTON_WORK_SWITCH_DELAYED : Controller.BUTTON_WORK_SWITCH);
    }

    @Override
    protected int bottomLeftExtraButtons() {
        return 1;
    }

    @Override
    protected int bottomRightButtons() {
        return 1;
    }

    @Override
    protected void init() {
        super.init();
        GuiSidebar bottomLeft = bottomLeftSidebar();
        rescanButton = new IconButton(
                bottomLeft.cellX(),
                bottomLeft.cellY(0),
                Component.translatable("gui.ae2pr.geo_prospector.rescan"),
                GuiTextures.BUTTON_SKIN,
                () -> GuiTextures.REPEAT,
                () -> false,
                () -> pressControlButton(Controller.BUTTON_RESCAN));
        addRenderableWidget(rescanButton);

        GuiSidebar bottomRight = bottomRightSidebar();
        redstoneButton = new IconButton(
                bottomRight.cellX(),
                bottomRight.cellY(0),
                Component.translatable("gui.ae2pr.geo_prospector.redstone"),
                GuiTextures.BUTTON_SKIN,
                this::redstoneIcon,
                () -> false,
                () -> pressControlButton(Controller.BUTTON_CYCLE_REDSTONE));
        addRenderableWidget(redstoneButton);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        for (int row = 0; row < Menu.OUTPUT_ROWS; row++) {
            for (int col = 0; col < Menu.OUTPUT_COLS; col++) {
                drawSlot(
                        graphics,
                        leftPos + Menu.OUTPUT_X + col * Menu.OUTPUT_STEP,
                        topPos + Menu.OUTPUT_Y + row * Menu.OUTPUT_STEP);
            }
        }
        drawSlot(graphics, leftPos + TARGET_X, topPos + TARGET_Y);
        Controller machine = menu.getMachine();
        if (machine != null) {
            ItemStack target = machine.getTargetDisplayStack();
            if (!target.isEmpty()) {
                graphics.renderItem(target, leftPos + TARGET_X, topPos + TARGET_Y);
            }
            PROGRESS_ARROW.draw(graphics, leftPos + ARROW_X, topPos + ARROW_Y, machine.getWorkProgress());
        } else {
            PROGRESS_ARROW.draw(graphics, leftPos + ARROW_X, topPos + ARROW_Y, 0.0F);
        }
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (super.renderCustomTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        Controller machine = menu.getMachine();
        if (machine != null && isHoveringTarget(mouseX, mouseY)) {
            GuiTooltips.render(graphics, font, buildTargetTooltip(machine), mouseX, mouseY);
            return true;
        }
        if (rescanButton != null && GuiTooltips.isTooltipTarget(rescanButton)) {
            List<Component> lines = List.of(
                    Component.translatable("gui.ae2pr.geo_prospector.rescan"),
                    Component.translatable("gui.ae2pr.geo_prospector.rescan.desc"));
            GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
            return true;
        }
        if (redstoneButton != null && GuiTooltips.isTooltipTarget(redstoneButton)) {
            Controller.RedstoneMode mode = redstoneMode();
            List<Component> lines = List.of(
                    Component.translatable("gui.ae2pr.geo_prospector.redstone"),
                    Component.translatable(
                            "gui.ae2pr.geo_prospector.redstone." + mode.name().toLowerCase(Locale.ROOT)));
            GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }

    private List<Component> buildTargetTooltip(Controller machine) {
        List<Component> lines = new ArrayList<>();
        ItemStack stack = machine.getTargetDisplayStack();
        if (stack.isEmpty()) {
            lines.add(Component.translatable("gui.ae2pr.geo_prospector.target.none"));
            lines.add(Component.translatable("gui.ae2pr.geo_prospector.depth", machine.getCursorY()));
            return lines;
        }
        lines.add(stack.getHoverName());
        lines.add(Component.translatable("gui.ae2pr.geo_prospector.depth", machine.getCursorY()));
        MiningEngineHook.TargetKind kind = machine.getTargetKind();
        MiningStratum stratum = machine.getTargetStratum();
        if (kind == MiningEngineHook.TargetKind.ORE) {
            lines.add(Component.translatable("gui.ae2pr.geo_prospector.target.ore"));
        } else if (kind == MiningEngineHook.TargetKind.STRATUM && stratum != null) {
            lines.add(Component.translatable(
                    "gui.ae2pr.geo_prospector.target.stratum", Component.translatable(stratum.translationKey())));
        } else if (kind == MiningEngineHook.TargetKind.UNBREAKABLE) {
            lines.add(Component.translatable("gui.ae2pr.geo_prospector.target.unbreakable"));
        } else if (kind == MiningEngineHook.TargetKind.OBSTACLE) {
            lines.add(Component.translatable("gui.ae2pr.geo_prospector.target.obstacle"));
        }
        if (kind == MiningEngineHook.TargetKind.ORE
                || kind == MiningEngineHook.TargetKind.STRATUM
                || kind == MiningEngineHook.TargetKind.OBSTACLE) {
            lines.add(Component.translatable(
                    "gui.ae2pr.geo_prospector.target.ore_chance", formatPercent(machine.getTargetOreChance())));
            lines.add(Component.translatable(
                    "gui.ae2pr.geo_prospector.target.break_chance", formatPercent(machine.getTargetBreakChance())));
        }
        return lines;
    }

    private boolean isHoveringTarget(int mouseX, int mouseY) {
        int rx = mouseX - leftPos;
        int ry = mouseY - topPos;
        return rx >= TARGET_X - 1 && rx <= TARGET_X + TARGET_SIZE && ry >= TARGET_Y - 1 && ry <= TARGET_Y + TARGET_SIZE;
    }

    private Controller.RedstoneMode redstoneMode() {
        Controller machine = menu.getMachine();
        return machine != null ? machine.getRedstoneMode() : Controller.RedstoneMode.IGNORE;
    }

    private ResourceLocation redstoneIcon() {
        return switch (redstoneMode()) {
            case IGNORE -> GuiTextures.REDSTONE_IGNORE;
            case HIGH -> GuiTextures.REDSTONE_HIGH;
            case LOW -> GuiTextures.REDSTONE_LOW;
        };
    }

    private void pressControlButton(int id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private static String formatPercent(double ratio) {
        double pct = ratio * 100.0D;
        if (pct >= 10.0D || Math.abs(pct - Math.rint(pct)) < 1e-4) {
            return String.format(Locale.ROOT, "%.0f%%", pct);
        }
        return String.format(Locale.ROOT, "%.2f%%", pct);
    }
}
