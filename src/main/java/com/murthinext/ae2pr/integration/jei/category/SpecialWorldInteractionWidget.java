package com.murthinext.ae2pr.integration.jei.category;

import com.mojang.math.Axis;
import com.murthinext.ae2pr.integration.jei.scene.VirtualWorldRenderer;
import com.murthinext.ae2pr.integration.jei.scene.VirtualWorldScene;
import java.util.Map;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.phys.AABB;

public final class SpecialWorldInteractionWidget implements IRecipeWidget {

    private static final ScreenRectangle AREA = new ScreenRectangle(
            0, 0, SpecialWorldInteractionCategory.WIDTH, SpecialWorldInteractionCategory.HEIGHT);
    private static final int SCENE_X = 6;
    private static final int SCENE_Y = 6;
    private static final int SCENE_WIDTH = 130;
    private static final int SCENE_HEIGHT = 138;
    private static final int TEXT_X = SCENE_X + SCENE_WIDTH + 6;
    private static final int TEXT_Y = 9;
    private static final int TEXT_WIDTH = SpecialWorldInteractionCategory.WIDTH - TEXT_X - 6;
    private static final int TITLE_COLOR = 0xFF2F3A44;
    private static final int TEXT_COLOR = 0xFF404040;
    private static final int ARROW_COLOR = 0xFF4A8DB8;
    private static final int SEPARATOR = 0xFFC2CCD4;
    private static final float BLOCK_YAW = 35.0F;
    private static final float BLOCK_PITCH = 25.0F;
    private static final AABB BLOCK_BOUNDS = new AABB(0.3D, 0.05D, -0.2D, 1.7D, 1.45D, 1.2D);
    private static final int ITEM_X = 98;
    private static final int ITEM_Y = 20;
    private static final float ITEM_SCALE = 2.0F;
    private static final float ARROW_FROM_X = 97.0F;
    private static final float ARROW_FROM_Y = 45.0F;
    private static final float ARROW_TO_X = 66.0F;
    private static final float ARROW_TO_Y = 69.0F;

    private final SpecialWorldInteractionCategory.Guide guide;
    private final VirtualWorldRenderer renderer;

    public SpecialWorldInteractionWidget(SpecialWorldInteractionCategory.Guide guide) {
        this.guide = guide;
        Level level = Minecraft.getInstance().level;
        LevelLightEngine lightEngine = level == null ? null : level.getLightEngine();
        VirtualWorldScene scene = new VirtualWorldScene(
                Map.of(BlockPos.ZERO, guide.block()), BLOCK_BOUNDS, lightEngine);
        renderer = new VirtualWorldRenderer(
                scene, SCENE_X, SCENE_Y, SCENE_WIDTH, SCENE_HEIGHT, BLOCK_YAW, BLOCK_PITCH);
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
    public void drawWidget(GuiGraphics graphics, double mouseX, double mouseY) {
        renderer.render(graphics, null, null);
        graphics.pose().pushPose();
        graphics.pose().translate(ITEM_X, ITEM_Y, 0.0F);
        graphics.pose().scale(ITEM_SCALE, ITEM_SCALE, 1.0F);
        graphics.renderItem(guide.item(), 0, 0);
        graphics.pose().popPose();
        drawArrow(graphics, ARROW_FROM_X, ARROW_FROM_Y, ARROW_TO_X, ARROW_TO_Y, ARROW_COLOR);
        drawText(graphics);
    }

    private static void drawArrow(
            GuiGraphics graphics, float startX, float startY, float endX, float endY, int color) {
        float dx = endX - startX;
        float dy = endY - startY;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 4.0F) {
            return;
        }
        float angle = (float) (Mth.atan2(dy, dx) * 180.0F / Math.PI);
        float headLength = Math.min(10.0F, length * 0.55F);
        int shaftLength = Math.max(1, (int) (length - headLength));
        graphics.pose().pushPose();
        graphics.pose().translate(startX, startY, 0.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        graphics.fill(0, -1, shaftLength, 2, color);
        for (int i = 0; i < headLength; i++) {
            int half = Math.round((headLength - i) * 0.55F);
            graphics.fill(shaftLength + i, -half, shaftLength + i + 1, half + 1, color);
        }
        graphics.pose().popPose();
    }

    private void drawText(GuiGraphics graphics) {
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, guide.title(), TEXT_X, TEXT_Y, TITLE_COLOR, false);
        graphics.fill(TEXT_X, TEXT_Y + 12, TEXT_X + TEXT_WIDTH, TEXT_Y + 13, SEPARATOR);
        graphics.drawWordWrap(font, guide.description(), TEXT_X, TEXT_Y + 18, TEXT_WIDTH, TEXT_COLOR);
    }
}
