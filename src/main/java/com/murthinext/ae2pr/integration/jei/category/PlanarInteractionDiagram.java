package com.murthinext.ae2pr.integration.jei.category;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.integration.jei.render.JeiArrows;
import com.murthinext.ae2pr.integration.jei.scene.VirtualWorldScene;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.RenderTypeHelper;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

final class PlanarInteractionDiagram {

    private static final int CELL_SIZE = 26;
    private static final int ITEM_DRAW_SIZE = 16;
    private static final int ARROW_HEAD_LENGTH = 5;
    private static final long CYCLE_MILLIS = 1000L;
    private static final int BORDER_COLOR = 0xFF8B9AA6;
    private static final int BACKGROUND_COLOR = 0xFFDFE6EB;
    private static final int HOVER_COLOR = 0x45FFFFFF;

    private static MultiBufferSource.BufferSource sharedBuffers;

    private final int columns;
    private final int rows;
    private final float pitch;
    private final List<BlockCell> blocks;
    private final List<ItemCell> items;
    private final List<ArrowPath> arrows;

    private final RandomSource random = RandomSource.create();

    private PlanarInteractionDiagram(
            int columns, int rows, float pitch, List<BlockCell> blocks, List<ItemCell> items, List<ArrowPath> arrows) {
        this.columns = columns;
        this.rows = rows;
        this.pitch = pitch;
        this.blocks = List.copyOf(blocks);
        this.items = List.copyOf(items);
        this.arrows = List.copyOf(arrows);
    }

    static Builder builder(int columns, int rows) {
        return new Builder(columns, rows);
    }

    record BlockCell(int col, int row, List<BlockState> states) {}

    record ItemCell(int col, int row, ItemStack stack) {}

    record ArrowPath(List<GridPoint> points) {}

    record GridPoint(float col, float row) {}

    void render(
            GuiGraphics graphics, int areaX, int areaY, int areaWidth, int areaHeight, double mouseX, double mouseY) {
        graphics.fill(areaX - 1, areaY - 1, areaX + areaWidth + 1, areaY + areaHeight + 1, BORDER_COLOR);
        graphics.fill(areaX, areaY, areaX + areaWidth, areaY + areaHeight, BACKGROUND_COLOR);

        int originX = originX(areaX, areaWidth);
        int originY = originY(areaY, areaHeight);

        renderBlocks(graphics, areaX, areaY, areaWidth, areaHeight, originX, originY);
        renderItems(graphics, originX, originY);
        renderArrows(graphics, originX, originY);
        renderHoverHighlight(graphics, originX, originY, mouseX, mouseY);
    }

    void addTooltip(
            ITooltipBuilder tooltip,
            int areaX,
            int areaY,
            int areaWidth,
            int areaHeight,
            double mouseX,
            double mouseY) {
        int originX = originX(areaX, areaWidth);
        int originY = originY(areaY, areaHeight);

        for (ItemCell cell : items) {
            if (isInCell(cell.col(), cell.row(), originX, originY, mouseX, mouseY)) {
                addItemTooltip(tooltip, cell.stack());
                return;
            }
        }
        for (BlockCell cell : blocks) {
            if (isInCell(cell.col(), cell.row(), originX, originY, mouseX, mouseY)) {
                BlockState state = currentState(cell);
                ItemStack stack = new ItemStack(state.getBlock());
                if (!stack.isEmpty()) {
                    addItemTooltip(tooltip, stack);
                } else {
                    tooltip.add(state.getBlock().getName());
                }
                return;
            }
        }
    }

    private void renderBlocks(
            GuiGraphics graphics, int areaX, int areaY, int areaWidth, int areaHeight, int originX, int originY) {
        if (blocks.isEmpty()) {
            return;
        }
        Map<BlockPos, BlockState> worldBlocks = new HashMap<>();
        for (BlockCell cell : blocks) {
            BlockPos pos = new BlockPos(cell.col(), rows - 1 - cell.row(), 0);
            worldBlocks.put(pos, currentState(cell));
        }

        Level level = Minecraft.getInstance().level;
        LevelLightEngine lightEngine = level == null ? null : level.getLightEngine();
        VirtualWorldScene scene = new VirtualWorldScene(worldBlocks, new AABB(0, 0, 0, columns, rows, 1), lightEngine);

        graphics.flush();
        Matrix4f guiTransform = graphics.pose().last().pose();
        Vector3f topLeft = guiTransform.transformPosition(new Vector3f(areaX, areaY, 0));
        Vector3f bottomRight = guiTransform.transformPosition(new Vector3f(areaX + areaWidth, areaY + areaHeight, 0));
        graphics.enableScissor(
                Mth.floor(topLeft.x), Mth.floor(topLeft.y), Mth.ceil(bottomRight.x), Mth.ceil(bottomRight.y));

        PoseStack pose = graphics.pose();
        try {
            Lighting.setupForFlatItems();
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            pose.pushPose();
            try {
                float centerX = originX + columns * CELL_SIZE / 2.0F;
                float centerY = originY + rows * CELL_SIZE / 2.0F;
                Matrix4f transform = new Matrix4f()
                        .translation(centerX, centerY, 150.0F)
                        .scale(CELL_SIZE, -CELL_SIZE, CELL_SIZE)
                        .rotateX(pitch * Mth.DEG_TO_RAD)
                        .translate(-columns / 2.0F, -rows / 2.0F, -0.5F);
                pose.mulPoseMatrix(transform);
                pose.last()
                        .normal()
                        .mul(new Matrix3f().scaling(1.0F, -1.0F, 1.0F).rotateX(pitch * Mth.DEG_TO_RAD));

                BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
                MultiBufferSource.BufferSource buffers = sharedBuffers();
                for (RenderType layer : RenderType.chunkBufferLayers()) {
                    for (BlockPos pos : scene.positions()) {
                        BlockState state = scene.getBlockState(pos);
                        BakedModel model = dispatcher.getBlockModel(state);
                        ModelData data = model.getModelData(scene, pos, state, ModelData.EMPTY);
                        random.setSeed(state.getSeed(pos));
                        if (!model.getRenderTypes(state, random, data).contains(layer)) {
                            continue;
                        }
                        pose.pushPose();
                        pose.translate(pos.getX(), pos.getY(), pos.getZ());
                        dispatcher.renderBatched(
                                state,
                                pos,
                                scene,
                                pose,
                                buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false)),
                                true,
                                random,
                                data,
                                layer);
                        pose.popPose();
                    }
                    buffers.endBatch();
                }
            } finally {
                pose.popPose();
            }
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            graphics.disableScissor();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            Lighting.setupFor3DItems();
        }
    }

    private void renderItems(GuiGraphics graphics, int originX, int originY) {
        int offset = (CELL_SIZE - ITEM_DRAW_SIZE) / 2;
        for (ItemCell cell : items) {
            int x = originX + cell.col() * CELL_SIZE + offset;
            int y = originY + cell.row() * CELL_SIZE + offset;
            graphics.renderItem(cell.stack(), x, y);
        }
    }

    private void renderArrows(GuiGraphics graphics, int originX, int originY) {
        for (ArrowPath arrow : arrows) {
            List<JeiArrows.Point> screenPoints = new ArrayList<>(arrow.points().size());
            for (GridPoint point : arrow.points()) {
                int px = originX + Math.round(point.col() * CELL_SIZE);
                int py = originY + Math.round(point.row() * CELL_SIZE);
                screenPoints.add(new JeiArrows.Point(px, py));
            }
            JeiArrows.drawPolyline(graphics, screenPoints, JeiArrows.DEFAULT_COLOR, ARROW_HEAD_LENGTH);
        }
    }

    private void renderHoverHighlight(GuiGraphics graphics, int originX, int originY, double mouseX, double mouseY) {
        for (ItemCell cell : items) {
            if (isInCell(cell.col(), cell.row(), originX, originY, mouseX, mouseY)) {
                fillCell(graphics, cell.col(), cell.row(), originX, originY);
                return;
            }
        }
        for (BlockCell cell : blocks) {
            if (isInCell(cell.col(), cell.row(), originX, originY, mouseX, mouseY)) {
                fillCell(graphics, cell.col(), cell.row(), originX, originY);
                return;
            }
        }
    }

    private static void fillCell(GuiGraphics graphics, int col, int row, int originX, int originY) {
        int x = originX + col * CELL_SIZE;
        int y = originY + row * CELL_SIZE;
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        graphics.fill(x, y, x + CELL_SIZE, y + CELL_SIZE, HOVER_COLOR);
        graphics.pose().popPose();
    }

    private int originX(int areaX, int areaWidth) {
        return areaX + (areaWidth - columns * CELL_SIZE) / 2;
    }

    private int originY(int areaY, int areaHeight) {
        return areaY + (areaHeight - rows * CELL_SIZE) / 2;
    }

    private static boolean isInCell(int col, int row, int originX, int originY, double mouseX, double mouseY) {
        int x = originX + col * CELL_SIZE;
        int y = originY + row * CELL_SIZE;
        return mouseX >= x && mouseX < x + CELL_SIZE && mouseY >= y && mouseY < y + CELL_SIZE;
    }

    private static MultiBufferSource.BufferSource sharedBuffers() {
        RenderSystem.assertOnRenderThread();
        if (sharedBuffers == null) {
            sharedBuffers = MultiBufferSource.immediate(new BufferBuilder(65536));
        }
        return sharedBuffers;
    }

    private static BlockState currentState(BlockCell cell) {
        List<BlockState> states = cell.states();
        if (states.size() == 1) {
            return states.get(0);
        }
        int index = (int) ((System.currentTimeMillis() / CYCLE_MILLIS) % states.size());
        return states.get(index);
    }

    private static void addItemTooltip(ITooltipBuilder tooltip, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        tooltip.addAll(stack.getTooltipLines(
                minecraft.player,
                minecraft.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL));
    }

    static final class Builder {

        private final int columns;
        private final int rows;
        private float pitch;
        private final List<BlockCell> blocks = new ArrayList<>();
        private final List<ItemCell> items = new ArrayList<>();
        private final List<ArrowPath> arrows = new ArrayList<>();

        private Builder(int columns, int rows) {
            this.columns = columns;
            this.rows = rows;
        }

        Builder pitch(float pitch) {
            this.pitch = pitch;
            return this;
        }

        Builder block(int col, int row, BlockState state) {
            blocks.add(new BlockCell(col, row, List.of(state)));
            return this;
        }

        Builder cyclingBlocks(int col, int row, List<BlockState> states) {
            blocks.add(new BlockCell(col, row, List.copyOf(states)));
            return this;
        }

        Builder item(int col, int row, ItemStack stack) {
            items.add(new ItemCell(col, row, stack));
            return this;
        }

        Builder arrow(GridPoint... points) {
            arrows.add(new ArrowPath(List.of(points)));
            return this;
        }

        PlanarInteractionDiagram build() {
            return new PlanarInteractionDiagram(columns, rows, pitch, blocks, items, arrows);
        }
    }
}
