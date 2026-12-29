package com.murthinext.ae2pr.api.machine.singleblock.client;

import com.murthinext.ae2pr.api.machine.client.AbstractMachineScreen;
import com.murthinext.ae2pr.api.machine.client.MachineStyleHook;
import com.murthinext.ae2pr.api.machine.side.SideConfig;
import com.murthinext.ae2pr.api.machine.singleblock.AbstractSingleblockMachineBlockEntity;
import com.murthinext.ae2pr.api.machine.singleblock.AbstractSingleblockMachineMenu;
import com.murthinext.nextui.client.GuiSidebar;
import com.murthinext.nextui.client.GuiTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public abstract class AbstractSingleblockMachineScreen<M extends AbstractSingleblockMachineMenu<?>>
        extends AbstractMachineScreen<M> {

    private static final int PANEL_MARGIN = 4;

    @Nullable
    private SideConfigButton sideConfigButton;

    @Nullable
    private SideConfigPanel sideConfigPanel;

    private boolean sideConfigOpen;

    protected AbstractSingleblockMachineScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guidePage() {
        return MachineStyleHook.of(menu.definition()).guidePage();
    }

    @Override
    protected int upgradeSlots() {
        return menu.upgradeSlotCount();
    }

    @Override
    @Nullable
    protected ItemLike upgradeMachine() {
        return upgradeSlots() > 0 ? menu.definition().block() : null;
    }

    @Override
    protected GuiTheme theme() {
        return MachineStyleHook.of(menu.definition()).theme();
    }

    @Override
    protected int toolbarButtons() {
        return 2;
    }

    @Override
    protected void init() {
        super.init();
        AbstractSingleblockMachineBlockEntity machine = menu.getMachine();
        SideConfig config = machine != null ? machine.getSideConfig() : new SideConfig();
        sideConfigPanel = new SideConfigPanel(config, this::pressSideConfigButton);
        GuiSidebar toolbar = toolbar();
        sideConfigButton =
                new SideConfigButton(toolbar.cellX(), toolbar.cellY(1), () -> sideConfigOpen, this::toggleSideConfig);
        addRenderableWidget(sideConfigButton);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (sideConfigOpen) {
            sideConfigPanel().render(graphics, font, panelBounds(), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (sideConfigOpen && sideConfigPanel().mouseClicked(mouseX, mouseY, button, panelBounds())) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (sideConfigOpen && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            toggleSideConfig();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public List<Rect2i> getGuiExtraAreas() {
        List<Rect2i> areas = new ArrayList<>(super.getGuiExtraAreas());
        if (sideConfigOpen) {
            areas.add(panelBounds());
        }
        return areas;
    }

    @Override
    protected boolean renderToolbarTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (super.renderToolbarTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        return sideConfigButton != null && sideConfigButton.renderTooltipIfTarget(graphics, font, mouseX, mouseY);
    }

    private SideConfigPanel sideConfigPanel() {
        return Objects.requireNonNull(sideConfigPanel);
    }

    private Rect2i panelBounds() {
        GuiSidebar toolbar = toolbar();
        int x = Math.max(2, toolbar.x() - PANEL_MARGIN - SideConfigPanel.WIDTH);
        return new Rect2i(x, toolbar.y(), SideConfigPanel.WIDTH, SideConfigPanel.HEIGHT);
    }

    private void toggleSideConfig() {
        sideConfigOpen = !sideConfigOpen;
    }

    private void pressSideConfigButton(SideConfig.Button button) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button.id());
        }
    }
}
