package com.murthinext.ae2pr.client.render.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.murthinext.ae2pr.api.client.scene.SceneBlockAccess;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

// 多方块成型预览的方块实体效果接口与注册入口
@OnlyIn(Dist.CLIENT)
@FunctionalInterface
public interface FormedPreviewRenderer {

    static void register(Block controller, FormedPreviewRenderer renderer) {
        FormedPreviewRegistry.register(controller, renderer);
    }

    @Nullable
    static FormedPreviewRenderer of(Block controller) {
        return FormedPreviewRegistry.of(controller);
    }

    record Context(
            SceneBlockAccess level,
            BlockPos origin,
            Direction facing,
            int repeatSlices,
            double time,
            Vec3 cameraRight,
            Vec3 cameraUp,
            Vec3 cameraForward) {

        public Vec3 eyeDirection() {
            return cameraForward.scale(100.0);
        }
    }

    void render(Context context, PoseStack pose, MultiBufferSource buffers);

    default boolean hidesEnergyCores() {
        return false;
    }

    default boolean hidesEnergyCells() {
        return false;
    }
}
