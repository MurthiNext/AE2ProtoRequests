package com.murthinext.ae2pr.api.client.render;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class GuiPixelUtils {

    private static final float MIN_DEVICE_SCALE = 1.0E-4F;

    private GuiPixelUtils() {}

    public static float deviceScale(Matrix4f pose) {
        Window window = Minecraft.getInstance().getWindow();
        float scale = (float) Math.hypot(pose.m00(), pose.m01());
        return Math.max(MIN_DEVICE_SCALE, scale * (float) window.getGuiScale());
    }

    public static float deviceScale(GuiGraphics graphics) {
        return deviceScale(graphics.pose().last().pose());
    }

    public static float pixelSize(Matrix4f pose) {
        return 1.0F / deviceScale(pose);
    }

    public static float snap(float value, float deviceScale) {
        return Math.round(value * deviceScale) / deviceScale;
    }

    public static float snapFloor(float value, float deviceScale) {
        return (float) Math.floor(value * deviceScale) / deviceScale;
    }

    public static float snapCeil(float value, float deviceScale) {
        return (float) Math.ceil(value * deviceScale) / deviceScale;
    }

    public static float snapLength(float length, float deviceScale) {
        return Math.max(1.0F, Math.round(length * deviceScale)) / deviceScale;
    }
}
