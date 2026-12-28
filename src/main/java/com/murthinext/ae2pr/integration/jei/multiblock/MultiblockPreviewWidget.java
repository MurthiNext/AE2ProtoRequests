package com.murthinext.ae2pr.integration.jei.multiblock;

import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.integration.jei.category.MultiblockPreviewCategory;
import com.murthinext.ae2pr.integration.jei.render.ItemStackAmountRenderer;
import com.murthinext.nextui.client.GuiPanels;
import com.murthinext.nextui.client.GuiSlots;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.inputs.IJeiGuiEventListener;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

public final class MultiblockPreviewWidget implements ISlottedRecipeWidget, IJeiGuiEventListener {

    private static final ScreenRectangle AREA =
            new ScreenRectangle(0, 0, MultiblockPreviewCategory.WIDTH, MultiblockPreviewCategory.HEIGHT);
    private static final ScreenRectangle VIEW = new ScreenRectangle(4, 22, 124, 148);
    private static final ScreenRectangle REPLACEMENTS = new ScreenRectangle(132, 34, 24, 126);
    private static final ScreenRectangle REPEAT_SLICES = new ScreenRectangle(8, 2, 46, 14);
    private static final ScreenRectangle LAYER = new ScreenRectangle(58, 2, 42, 14);
    private static final ScreenRectangle LAYER_WITHOUT_FORMED = new ScreenRectangle(86, 2, 42, 14);
    private static final ScreenRectangle FORMED = new ScreenRectangle(104, 2, 24, 14);
    private static final ScreenRectangle RESET = new ScreenRectangle(132, 2, 24, 14);
    private static final ScreenRectangle MATERIAL_PREV = new ScreenRectangle(2, 200, 12, 18);
    private static final ScreenRectangle MATERIAL_NEXT = new ScreenRectangle(144, 200, 12, 18);
    private static final int MATERIAL_X = 16;
    private static final int MATERIAL_Y = 201;
    private static final int MATERIAL_COLUMNS = 7;
    private static final int MATERIAL_PAGE_SIZE = MATERIAL_COLUMNS - 1;
    private static final int REPLACEMENT_ROWS = 7;
    private static final int SLOT = GuiSlots.SIZE;
    private static final int TEXT = 0xFF404850;
    private static final int MUTED = 0xFF687987;
    private static final int BORDER = 0xFF8B9AA6;
    private static final int ACCENT = GuiPanels.COLOR_HIGHLIGHT;
    private static final int ACCENT_HOVER = 0xFFA4CCF5;

    private static final Map<ResourceLocation, WeakReference<MultiblockPreviewWidget>> OPEN_WIDGETS = new HashMap<>();

    private final MultiblockPreviewRecipe recipe;
    private final MultiblockPreview preview;
    private final MultiblockPreviewRenderer renderer;
    private final List<IRecipeSlotDrawable> materialSlots;

    @Nullable
    private MultiblockPreview.Cell selected;

    private int replacementOffset;
    private int materialOffset;
    private long syncedMaterialRevision = Long.MIN_VALUE;
    private int syncedMaterialOffset = -1;
    private int visibleMaterialCount;
    private boolean rotating;
    private double dragDistance;

    private double cachedHoverMouseX = Double.NaN;
    private double cachedHoverMouseY = Double.NaN;
    private long cachedHoverViewVersion = Long.MIN_VALUE;
    private long cachedHoverPreviewRevision = Long.MIN_VALUE;

    @Nullable
    private MultiblockPreview.Cell cachedHovered;

    @Nullable
    private MultiblockPreview.Cell cachedReplacementCell;

    private long cachedReplacementRevision = Long.MIN_VALUE;
    private boolean[] cachedCanReplace = new boolean[0];
    private ItemStack[] cachedReplacementStacks = new ItemStack[0];

    public MultiblockPreviewWidget(MultiblockPreviewRecipe recipe, List<IRecipeSlotDrawable> materialSlots) {
        this.recipe = recipe;
        this.materialSlots = List.copyOf(materialSlots);
        Minecraft minecraft = Minecraft.getInstance();
        preview = new MultiblockPreview(
                recipe.controller(),
                recipe.pattern(),
                recipe.facade(),
                minecraft.level == null ? null : minecraft.level.getLightEngine());
        renderer = new MultiblockPreviewRenderer(preview, VIEW.left(), VIEW.top(), VIEW.width(), VIEW.height());
        syncMaterialSlots();
        OPEN_WIDGETS.put(recipe.id(), new WeakReference<>(this));
    }

    public static void addMaterialSlots(IRecipeLayoutBuilder builder) {
        for (int i = 0; i < MATERIAL_COLUMNS; i++) {
            builder.addSlot(RecipeIngredientRole.RENDER_ONLY, MATERIAL_X + i * SLOT, MATERIAL_Y)
                    .setCustomRenderer(VanillaTypes.ITEM_STACK, ItemStackAmountRenderer.INSTANCE);
        }
    }

    public static List<ItemStack> materials(MultiblockPreviewRecipe recipe) {
        WeakReference<MultiblockPreviewWidget> reference = OPEN_WIDGETS.get(recipe.id());
        MultiblockPreviewWidget widget = reference == null ? null : reference.get();
        return widget == null ? recipe.defaultMaterials() : widget.preview.materials();
    }

    @Override
    public ScreenPosition getPosition() {
        return AREA.position();
    }

    @Override
    public ScreenRectangle getScreenRectangle() {
        return AREA;
    }

    @Override
    public ScreenRectangle getArea() {
        return AREA;
    }

    @Override
    public void drawWidget(GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        OPEN_WIDGETS.put(recipe.id(), new WeakReference<>(this));
        drawButton(graphics, RESET, "R", true, false, mouseX, mouseY);
        if (preview.supportsFormed()) {
            drawButton(graphics, FORMED, "F", true, preview.isFormed(), mouseX, mouseY);
        }
        drawButton(
                graphics,
                layerArea(),
                preview.layer() < 0 ? "L: *" : "L:" + (preview.layer() + 1),
                true,
                false,
                mouseX,
                mouseY);
        if (hasRepeatSlices()) {
            int maxRepeatSlices = recipe.maxRepeatSlices().getAsInt();
            if (preview.repeatSlices() > maxRepeatSlices) {
                changeRepeatSlices(0);
            }
            drawButton(
                    graphics,
                    REPEAT_SLICES,
                    "LEN: " + preview.repeatSlices(),
                    canChangeRepeatSlices(),
                    false,
                    mouseX,
                    mouseY);
        }

        graphics.fill(VIEW.left() - 1, VIEW.top() - 1, VIEW.right() + 1, VIEW.bottom() + 1, BORDER);
        graphics.fill(VIEW.left(), VIEW.top(), VIEW.right(), VIEW.bottom(), 0xFFDFE6EB);
        MultiblockPreview.Cell hovered = pickHovered(mouseX, mouseY);
        renderer.render(graphics, selected == null ? null : selected.pos(), hovered == null ? null : hovered.pos());

        drawCentered(graphics, text("replace"), REPLACEMENTS.left() - 2, VIEW.top(), 30);
        ensureReplacementCache();
        List<Block> replacements = replacements();
        for (int i = 0; i < REPLACEMENT_ROWS && replacementOffset + i < replacements.size(); i++) {
            int index = replacementOffset + i;
            Block block = replacements.get(index);
            int x = REPLACEMENTS.left() + 2;
            int y = REPLACEMENTS.top() + i * SLOT;
            boolean current =
                    selected != null && preview.getBlockState(selected.pos()).is(block);
            graphics.fill(x, y, x + SLOT, y + SLOT, current ? ACCENT : 0xFFC2CCD4);
            graphics.renderItem(cachedReplacementStacks[index], x + 1, y + 1);
            if (selected != null && !cachedCanReplace[index]) {
                graphics.fill(x, y, x + SLOT, y + SLOT, 0x99838A91);
            }
        }
        if (replacements.size() > REPLACEMENT_ROWS) {
            int trackHeight = REPLACEMENTS.height();
            int thumb = Math.max(8, trackHeight * REPLACEMENT_ROWS / replacements.size());
            int top = REPLACEMENTS.top()
                    + (trackHeight - thumb) * replacementOffset / (replacements.size() - REPLACEMENT_ROWS);
            int x = REPLACEMENTS.right();
            graphics.fill(x, REPLACEMENTS.top(), x + 2, REPLACEMENTS.bottom(), 0xFFC2CCD4);
            graphics.fill(x, top, x + 2, top + thumb, MUTED);
        }
        graphics.drawString(font, text("materials"), 4, 189, TEXT, false);
        syncMaterialSlots();
        List<ItemStack> materials = preview.materials();
        for (int i = 0; i < visibleMaterialCount; i++) {
            int x = MATERIAL_X + i * SLOT;
            GuiSlots.draw(graphics, x, MATERIAL_Y);
            IRecipeSlotDrawable slot = materialSlots.get(i);
            slot.draw(graphics, slot.isMouseOver(mouseX, mouseY));
        }
        drawButton(graphics, MATERIAL_PREV, "<", materialOffset > 0, false, mouseX, mouseY);
        drawButton(
                graphics,
                MATERIAL_NEXT,
                ">",
                materialOffset + MATERIAL_COLUMNS < materials.size(),
                false,
                mouseX,
                mouseY);
    }

    @Override
    public Optional<RecipeSlotUnderMouse> getSlotUnderMouse(double mouseX, double mouseY) {
        syncMaterialSlots();
        for (int i = 0; i < visibleMaterialCount; i++) {
            IRecipeSlotDrawable slot = materialSlots.get(i);
            if (slot.isMouseOver(mouseX, mouseY)) {
                return Optional.of(new RecipeSlotUnderMouse(slot, getPosition()));
            }
        }
        return Optional.empty();
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, double mouseX, double mouseY) {
        if (contains(RESET, mouseX, mouseY)) {
            tooltip.add(text("reset"));
            return;
        }
        if (preview.supportsFormed() && contains(FORMED, mouseX, mouseY)) {
            tooltip.add(text(preview.isFormed() ? "formed" : "unformed"));
            return;
        }
        if (contains(layerArea(), mouseX, mouseY)) {
            tooltip.add(
                    preview.layer() < 0 ? text("all_layers") : text("layer", AmountText.exact(preview.layer() + 1)));
            return;
        }
        if (hasRepeatSlices() && contains(REPEAT_SLICES, mouseX, mouseY)) {
            tooltip.add(text(
                    "repeat_slices_hint",
                    AmountText.exact(recipe.pattern().minRepeatSlices()),
                    AmountText.exact(recipe.maxRepeatSlices().getAsInt())));
            return;
        }
        if (contains(MATERIAL_PREV, mouseX, mouseY) && materialOffset > 0) {
            tooltip.add(text("prev_page"));
            return;
        }
        if (contains(MATERIAL_NEXT, mouseX, mouseY)
                && materialOffset + MATERIAL_COLUMNS < preview.materials().size()) {
            tooltip.add(text("next_page"));
            return;
        }
        int replacement = replacementIndex(mouseX, mouseY);
        if (replacement >= 0 && selected != null) {
            ensureReplacementCache();
            addItemTooltip(tooltip, cachedReplacementStacks[replacement]);
            tooltip.add(text("apply"));
            return;
        }
        MultiblockPreview.Cell hovered = pickHovered(mouseX, mouseY);
        if (hovered != null) {
            addItemTooltip(
                    tooltip, new ItemStack(preview.getBlockState(hovered.pos()).getBlock()));
            if (hovered.predicate().hasOrientation()) {
                tooltip.add(text("orientation"));
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        rotating = false;
        dragDistance = 0;
        if (button != 0 && button != 1) {
            return false;
        }
        if (contains(layerArea(), mouseX, mouseY)) {
            changeLayer(button == 0 ? 1 : -1);
            return true;
        }
        if (canChangeRepeatSlices() && contains(REPEAT_SLICES, mouseX, mouseY)) {
            int step = Screen.hasShiftDown() ? 5 : 1;
            changeRepeatSlices(button == 0 ? step : -step);
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (contains(VIEW, mouseX, mouseY)) {
            rotating = true;
            return true;
        }
        if (preview.supportsFormed() && contains(FORMED, mouseX, mouseY)) {
            preview.setFormed(!preview.isFormed());
            return true;
        }
        if (contains(RESET, mouseX, mouseY)) {
            renderer.reset();
            preview.setLayer(-1);
            preview.setFormed(false);
            preview.resetBlocks();
            replacementOffset = 0;
            materialOffset = 0;
        } else if (contains(MATERIAL_PREV, mouseX, mouseY)) {
            if (materialOffset <= 0) {
                return false;
            }
            materialOffset = Math.max(0, materialOffset - MATERIAL_PAGE_SIZE);
        } else if (contains(MATERIAL_NEXT, mouseX, mouseY)) {
            int max = Math.max(0, preview.materials().size() - MATERIAL_COLUMNS);
            if (materialOffset >= max) {
                return false;
            }
            materialOffset = Math.min(max, materialOffset + MATERIAL_PAGE_SIZE);
        } else {
            int index = replacementIndex(mouseX, mouseY);
            if (index < 0 || selected == null) {
                return false;
            }
            preview.replace(selected, replacements().get(index));
        }
        syncMaterialSlots();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!rotating || button != 0) {
            return false;
        }
        dragDistance += Math.abs(dragX) + Math.abs(dragY);
        if (dragDistance > 3.0) {
            renderer.rotate(dragX, dragY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || !rotating) {
            return false;
        }
        rotating = false;
        if (dragDistance <= 3.0) {
            selected = renderer.pick(mouseX, mouseY);
            replacementOffset = 0;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollDelta) {
        if (contains(VIEW, mouseX, mouseY)) {
            renderer.zoom(scrollDelta);
        } else if (mouseX >= REPLACEMENTS.left() - 2
                && mouseY >= REPLACEMENTS.top()
                && mouseY < REPLACEMENTS.bottom()) {
            replacementOffset = Mth.clamp(
                    replacementOffset - (int) Math.signum(scrollDelta),
                    0,
                    Math.max(0, replacements().size() - REPLACEMENT_ROWS));
        } else if (mouseY >= MATERIAL_Y - 2) {
            materialOffset = Mth.clamp(
                    materialOffset - (int) Math.signum(scrollDelta),
                    0,
                    Math.max(0, preview.materials().size() - MATERIAL_COLUMNS));
            syncMaterialSlots();
        } else {
            return false;
        }
        return true;
    }

    @Nullable
    private MultiblockPreview.Cell pickHovered(double mouseX, double mouseY) {
        if (rotating && dragDistance > 3.0) {
            return null;
        }
        long viewVersion = renderer.viewVersion();
        long previewRevision = preview.revision();
        if (mouseX == cachedHoverMouseX
                && mouseY == cachedHoverMouseY
                && viewVersion == cachedHoverViewVersion
                && previewRevision == cachedHoverPreviewRevision) {
            return cachedHovered;
        }
        cachedHoverMouseX = mouseX;
        cachedHoverMouseY = mouseY;
        cachedHoverViewVersion = viewVersion;
        cachedHoverPreviewRevision = previewRevision;
        cachedHovered = renderer.pick(mouseX, mouseY);
        return cachedHovered;
    }

    private void ensureReplacementCache() {
        long previewRevision = preview.revision();
        if (cachedReplacementCell == selected && cachedReplacementRevision == previewRevision) {
            return;
        }
        cachedReplacementCell = selected;
        cachedReplacementRevision = previewRevision;
        List<Block> replacements = replacements();
        int count = replacements.size();
        cachedCanReplace = new boolean[count];
        cachedReplacementStacks = new ItemStack[count];
        for (int i = 0; i < count; i++) {
            Block block = replacements.get(i);
            cachedReplacementStacks[i] = new ItemStack(block);
            cachedCanReplace[i] = selected != null && preview.canReplace(selected, block);
        }
    }

    private void changeLayer(int delta) {
        int layer = preview.layer() + delta;
        preview.setLayer(layer < -1 ? preview.getHeight() - 1 : layer >= preview.getHeight() ? -1 : layer);
        if (selected != null && !preview.isVisible(selected.pos())) {
            selected = null;
            replacementOffset = 0;
        }
    }

    private void changeRepeatSlices(int delta) {
        int repeatSlices = Mth.clamp(
                preview.repeatSlices() + delta,
                recipe.pattern().minRepeatSlices(),
                recipe.maxRepeatSlices().getAsInt());
        if (repeatSlices != preview.repeatSlices()) {
            preview.setRepeatSlices(repeatSlices);
            selected = null;
            replacementOffset = 0;
            materialOffset = 0;
            syncMaterialSlots();
        }
    }

    private ScreenRectangle layerArea() {
        return preview.supportsFormed() ? LAYER : LAYER_WITHOUT_FORMED;
    }

    private boolean canChangeRepeatSlices() {
        return recipe.maxRepeatSlices().getAsInt() > recipe.pattern().minRepeatSlices();
    }

    private boolean hasRepeatSlices() {
        return recipe.pattern().maxRepeatSlices() > 0;
    }

    private List<Block> replacements() {
        return selected == null ? List.of() : selected.candidates();
    }

    private int replacementIndex(double mouseX, double mouseY) {
        if (!contains(REPLACEMENTS, mouseX, mouseY)) {
            return -1;
        }
        int index = replacementOffset + (int) (mouseY - REPLACEMENTS.top()) / SLOT;
        return index < replacements().size() ? index : -1;
    }

    private void syncMaterialSlots() {
        List<ItemStack> materials = preview.materials();
        int maxOffset = Math.max(0, materials.size() - MATERIAL_COLUMNS);
        if (materialOffset > maxOffset) {
            materialOffset = maxOffset;
        }
        long revision = preview.revision();
        if (syncedMaterialRevision == revision && syncedMaterialOffset == materialOffset) {
            return;
        }
        syncedMaterialRevision = revision;
        syncedMaterialOffset = materialOffset;
        visibleMaterialCount = Math.min(materialSlots.size(), materials.size());
        for (int i = 0; i < materialSlots.size(); i++) {
            IRecipeSlotDrawable slot = materialSlots.get(i);
            slot.clearDisplayOverrides();
            int index = i == 0 ? 0 : materialOffset + i;
            if (index < materials.size()) {
                slot.createDisplayOverrides().addItemStack(materials.get(index).copy());
            }
        }
    }

    private static boolean contains(ScreenRectangle area, double mouseX, double mouseY) {
        return mouseX >= area.left() && mouseX < area.right() && mouseY >= area.top() && mouseY < area.bottom();
    }

    private static void drawButton(
            GuiGraphics graphics,
            ScreenRectangle area,
            String label,
            boolean enabled,
            boolean active,
            double mouseX,
            double mouseY) {
        boolean hovered = enabled && contains(area, mouseX, mouseY);
        int color =
                !enabled ? 0xFFE4E8EB : (active ? (hovered ? ACCENT_HOVER : ACCENT) : (hovered ? ACCENT : 0xFFC2CCD4));
        graphics.fill(area.left(), area.top(), area.right(), area.bottom(), BORDER);
        graphics.fill(area.left() + 1, area.top() + 1, area.right() - 1, area.bottom() - 1, color);
        Font font = Minecraft.getInstance().font;
        graphics.drawString(
                font,
                label,
                area.left() + (area.width() - font.width(label)) / 2,
                area.top() + (area.height() - font.lineHeight) / 2,
                enabled ? TEXT : 0xFF9AA5AE,
                false);
    }

    private static void drawCentered(GuiGraphics graphics, Component label, int x, int y, int width) {
        Font font = Minecraft.getInstance().font;
        String clipped = font.plainSubstrByWidth(label.getString(), width);
        graphics.drawString(font, clipped, x + (width - font.width(clipped)) / 2, y, TEXT, false);
    }

    private static void addItemTooltip(ITooltipBuilder tooltip, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        tooltip.addAll(stack.getTooltipLines(
                minecraft.player,
                minecraft.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL));
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("jei.ae2pr.multiblock." + key, args);
    }
}
