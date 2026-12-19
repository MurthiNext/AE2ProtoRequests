package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import static com.murthinext.ae2pr.machine.integrated_mass_fabricator.Controller.FIELD_REVEAL_TICKS;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class Renderer implements BlockEntityRenderer<Controller> {

    // 信标光束着色器直接使用纹理颜色，不会把朝下的天花板花纹压暗。
    private static final RenderType FIELD = RenderType.beaconBeam(Ids.of("textures/vfx/mass_field_inlay.png"), true);
    private static final RenderType FIELD_REVEAL =
            RenderType.beaconBeam(Ids.of("textures/vfx/mass_field_inlay_reveal.png"), true);
    private static final FieldPart[] FIELD_PARTS = FieldPart.values();
    private static final int FRAMES_PER_PART = 10;
    private static final float HALF = Structure.FIELD_WIDTH / 2.0F;
    private static final float OFFSET = 0.003F;

    private final MatterSingularity singularity = new MatterSingularity();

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
        var level = controller.getLevel();
        double age = controller.fieldAnimationAge(partialTick);
        if (age < 0 || level == null) {
            return;
        }
        var floorCenter = controller.floorCenter();
        var floor = floorCenter.subtract(controller.getBlockPos());
        pose.pushPose();
        pose.translate(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
        if (age >= FIELD_REVEAL_TICKS) {
            renderLayer(pose.last(), buffers.getBuffer(FIELD), 0, 0, 1, 1);
            DataFlow.render(pose.last(), buffers, age - FIELD_REVEAL_TICKS, floorCenter.asLong());
        } else {
            renderReveal(pose.last(), buffers.getBuffer(FIELD_REVEAL), (float) (age / FIELD_REVEAL_TICKS));
        }
        float presence = Mth.clamp((float) (age / FIELD_REVEAL_TICKS), 0, 1);
        presence = presence * presence * (3 - 2 * presence);
        if (presence > 0) {
            double time = (double) level.getGameTime() + partialTick;
            Vec3 center = new Vec3(
                    floorCenter.getX() + 0.5,
                    floorCenter.getY() + MatterSingularity.CENTER_Y,
                    floorCenter.getZ() + 0.5);
            Vec3 eye = Minecraft.getInstance()
                    .gameRenderer
                    .getMainCamera()
                    .getPosition()
                    .subtract(center);
            singularity.render(pose, buffers, eye, time, presence);
        }
        pose.popPose();
    }

    private static void renderReveal(PoseStack.Pose pose, VertexConsumer buffer, float progress) {
        for (FieldPart part : FIELD_PARTS) {
            if (progress < part.start) {
                break;
            }
            int row = part.row;
            int frame = part.frameAt(progress);
            float u0 = frame / (float) FRAMES_PER_PART;
            float v0 = row / (float) FIELD_PARTS.length;
            float u1 = (frame + 1) / (float) FRAMES_PER_PART;
            float v1 = (row + 1) / (float) FIELD_PARTS.length;
            renderLayer(pose, buffer, u0, v0, u1, v1);
        }
    }

    private static void renderLayer(
            PoseStack.Pose pose, VertexConsumer buffer, float u0, float v0, float u1, float v1) {
        plane(pose, buffer, 1 + OFFSET, 1, u0, v0, u1, v1);
        plane(pose, buffer, Structure.PLANE_SEPARATION - OFFSET, -1, u0, v0, u1, v1);
    }

    private static void plane(
            PoseStack.Pose pose, VertexConsumer buffer, float y, int normal, float u0, float v0, float u1, float v1) {
        vertex(pose, buffer, -HALF, y, -HALF * normal, u0, v0, normal);
        vertex(pose, buffer, -HALF, y, HALF * normal, u0, v1, normal);
        vertex(pose, buffer, HALF, y, HALF * normal, u1, v1, normal);
        vertex(pose, buffer, HALF, y, -HALF * normal, u1, v0, normal);
    }

    private static void vertex(
            PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int normal) {
        buffer.vertex(pose.pose(), x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, normal, 0)
                .endVertex();
    }

    // 纹理图集按部件分行，每行从左到右对应一个部件的描绘过程。
    private enum FieldPart {
        INNER_MARKS(0, 0.0F, 0.16F),
        INNER_ARCS(1, 0.10F, 0.39F),
        NODES(2, 0.28F, 0.52F),
        FRAME(3, 0.38F, 0.84F),
        OUTER_ARCS(4, 0.73F, 1.0F);

        private final int row;
        private final float start;
        private final float end;

        FieldPart(int row, float start, float end) {
            this.row = row;
            this.start = start;
            this.end = end;
        }

        int frameAt(float progress) {
            float localProgress = Mth.clamp((progress - start) / (end - start), 0.0F, 1.0F);
            return (int) (localProgress * (FRAMES_PER_PART - 1));
        }
    }
}
