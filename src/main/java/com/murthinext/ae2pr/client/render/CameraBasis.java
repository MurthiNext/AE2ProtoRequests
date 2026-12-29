package com.murthinext.ae2pr.client.render;

import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public record CameraBasis(Vec3 eye, Vec3 right, Vec3 up) {

    public static CameraBasis fromMainCamera(Vec3 origin) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return new CameraBasis(
                camera.getPosition().subtract(origin),
                new Vec3(camera.getLeftVector()).scale(-1.0),
                new Vec3(camera.getUpVector()));
    }

    public static CameraBasis fromPreview(FormedPreviewRenderer.Context context) {
        return new CameraBasis(context.eyeDirection(), context.cameraRight(), context.cameraUp());
    }
}
