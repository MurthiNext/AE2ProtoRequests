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
    private static final float ROTATION_EPSILON = 1.0E-5F;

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

    public static float snapX(Matrix4f pose, float x) {
        if (hasRotation(pose)) {
            return x;
        }
        float scaleX = pose.m00();
        if (Math.abs(scaleX) < MIN_DEVICE_SCALE) {
            return x;
        }
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        double screenPx = (scaleX * (double) x + pose.m30()) * guiScale;
        return (float) ((Math.round(screenPx) / guiScale - pose.m30()) / scaleX);
    }

    public static float snapY(Matrix4f pose, float y) {
        if (hasRotation(pose)) {
            return y;
        }
        float scaleY = pose.m11();
        if (Math.abs(scaleY) < MIN_DEVICE_SCALE) {
            return y;
        }
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        double screenPx = (scaleY * (double) y + pose.m31()) * guiScale;
        return (float) ((Math.round(screenPx) / guiScale - pose.m31()) / scaleY);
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

    public static float snapBorderPixels(float deviceScale) {
        return Math.max(1.0F, Math.round(deviceScale));
    }

    private static boolean hasRotation(Matrix4f pose) {
        return Math.abs(pose.m01()) > ROTATION_EPSILON || Math.abs(pose.m10()) > ROTATION_EPSILON;
    }
}
