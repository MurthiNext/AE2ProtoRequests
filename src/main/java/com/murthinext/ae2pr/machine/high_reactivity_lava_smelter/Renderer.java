package com.murthinext.ae2pr.machine.high_reactivity_lava_smelter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.client.render.TexturedBoxRenderer;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

final class Renderer implements BlockEntityRenderer<Controller> {

    private static final ResourceLocation ALIEN_LAVA_STILL = Ids.of("block/fluid/alien_lava_still");
    private static final ResourceLocation LAVA_STILL =
            ResourceLocation.fromNamespaceAndPath("minecraft", "block/lava_still");

    private static final float SURFACE_HEIGHT = 0.875F;
    private static final float INSET = 0.02F;

    Renderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            Controller controller,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!controller.isFormed()) {
            return;
        }
        BlockPos pos = controller.getBlockPos();
        Direction facing = controller.getBlockState().getValue(MultiblockControllerBlock.FACING);
        renderPool(
                pos,
                facing,
                controller.isMirrorSide(),
                controller.isMirrorFront(),
                controller.getDurability() > 0,
                pose,
                buffers);
    }

    static void renderPreview(FormedPreviewRenderer.Context context, PoseStack pose, MultiBufferSource buffers) {
        renderPool(context.origin(), context.facing(), false, false, false, pose, buffers);
    }

    private static void renderPool(
            BlockPos pos,
            Direction facing,
            boolean mirrorSide,
            boolean mirrorFront,
            boolean alienLava,
            PoseStack pose,
            MultiBufferSource buffers) {
        List<BlockPos> cells = Structure.poolCells(pos, facing, mirrorSide, mirrorFront);
        TexturedBoxRenderer.HorizontalBounds bounds = TexturedBoxRenderer.horizontalBounds(cells);

        float x0 = bounds.minX() - pos.getX() + INSET;
        float x1 = bounds.maxX() + 1 - pos.getX() - INSET;
        float z0 = bounds.minZ() - pos.getZ() + INSET;
        float z1 = bounds.maxZ() + 1 - pos.getZ() - INSET;
        float y0 = bounds.y() - pos.getY() + INSET;
        float y1 = bounds.y() - pos.getY() + SURFACE_HEIGHT;

        TextureAtlasSprite sprite = TexturedBoxRenderer.blockSprite(alienLava ? ALIEN_LAVA_STILL : LAVA_STILL);
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        Matrix4f matrix = pose.last().pose();
        TexturedBoxRenderer.emitTiledBox(consumer, matrix, sprite, x0, y0, z0, x1, y1, z1, 255, 255, 255, 255);
    }
}
