package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.mojang.blaze3d.platform.Window;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ClipBand;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.EntranceTimeline;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.OpeningPixel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.Starfield;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 终端画布缩放映射、剧情树相机平移/平滑缩放与斜边剪裁带管理
@OnlyIn(Dist.CLIENT)
final class TreeViewport {

    static final int CANVAS_WIDTH = 548;
    static final int CANVAS_HEIGHT = 340;
    static final int MAIN_X = 4;
    static final int MAIN_Y = 8;
    static final int MAIN_WIDTH = 540;
    static final int MAIN_HEIGHT = 324;
    static final float MAIN_SLANT = TerminalPanel.slant(MAIN_HEIGHT);
    static final int TREE_LEFT = 52;
    static final int TREE_TOP = 68;
    static final float DEFAULT_ZOOM = 0.7F;

    private static final float PAN_LIMIT = 4352;
    private static final float ZOOM_STEP = 0.2F;
    private static final float MIN_ZOOM = 0.25F;
    private static final float MAX_ZOOM = 3F;
    private static final long ZOOM_DURATION = 200;

    private List<ClipBand> treeClipBands = List.of();
    private float panX;
    private float panY;
    private boolean panning;
    private float contentZoom = DEFAULT_ZOOM;
    private float zoomFrom = DEFAULT_ZOOM;
    private float zoomTarget = DEFAULT_ZOOM;
    private float zoomAnchorX;
    private float zoomAnchorY;
    private long zoomStarted;
    private float canvasScale = 1;
    private float canvasLeft;
    private float canvasTop;
    private int framebufferWidth;
    private int framebufferHeight;

    record ViewState(float panX, float panY, float zoom) {}

    ViewState snapshot() {
        return new ViewState(panX, panY, contentZoom);
    }

    void restore(ViewState state) {
        if (state == null) {
            return;
        }
        panX = Mth.clamp(state.panX(), -PAN_LIMIT, PAN_LIMIT);
        panY = Mth.clamp(state.panY(), -PAN_LIMIT, PAN_LIMIT);
        float zoom = Mth.clamp(state.zoom(), MIN_ZOOM, MAX_ZOOM);
        contentZoom = zoom;
        zoomFrom = zoom;
        zoomTarget = zoom;
        panning = false;
    }

    void resize(int screenWidth, int screenHeight, Window window) {
        canvasScale = Math.max(
                0.1F,
                Math.min(1.5F, Math.min((screenWidth - 12.0F) / CANVAS_WIDTH, (screenHeight - 12.0F) / CANVAS_HEIGHT)));
        canvasLeft = (screenWidth - CANVAS_WIDTH * canvasScale) / 2;
        canvasTop = (screenHeight - CANVAS_HEIGHT * canvasScale) / 2;
        double guiScale = window.getGuiScale();
        treeClipBands = ClipBand.slantPanel(
                (canvasLeft + MAIN_X * canvasScale) * guiScale,
                (canvasTop + MAIN_Y * canvasScale) * guiScale,
                MAIN_WIDTH * canvasScale * guiScale,
                MAIN_HEIGHT * canvasScale * guiScale,
                MAIN_SLANT * canvasScale * guiScale);
        framebufferWidth = window.getWidth();
        framebufferHeight = window.getHeight();
    }

    boolean needsResize(int screenWidth, int screenHeight, Window window) {
        return screenWidth != window.getGuiScaledWidth()
                || screenHeight != window.getGuiScaledHeight()
                || framebufferWidth != window.getWidth()
                || framebufferHeight != window.getHeight();
    }

    void beginZoom(double mouseX, double mouseY, double amount) {
        float target = Mth.clamp(zoomTarget + (float) amount * ZOOM_STEP, MIN_ZOOM, MAX_ZOOM);
        if (target == zoomTarget) {
            return;
        }
        zoomFrom = contentZoom;
        zoomStarted = Util.getMillis();
        zoomAnchorX = (float) localX(mouseX);
        zoomAnchorY = (float) localY(mouseY);
        zoomTarget = target;
    }

    void updateZoom(long now, Starfield starfield) {
        if (contentZoom == zoomTarget) {
            return;
        }
        float progress = (now - zoomStarted) / (float) ZOOM_DURATION;
        float zoom = progress >= 1 ? zoomTarget : Mth.lerp(MathUtils.easeOutCubic(progress), zoomFrom, zoomTarget);
        panX = Mth.clamp(
                zoomAnchorX - TREE_LEFT - (zoomAnchorX - TREE_LEFT - panX) / contentZoom * zoom, -PAN_LIMIT, PAN_LIMIT);
        panY = Mth.clamp(
                zoomAnchorY - TREE_TOP - (zoomAnchorY - TREE_TOP - panY) / contentZoom * zoom, -PAN_LIMIT, PAN_LIMIT);
        starfield.zoom(zoom, zoomAnchorX, zoomAnchorY);
        contentZoom = zoom;
    }

    void startPan() {
        panning = true;
    }

    void stopPan() {
        panning = false;
    }

    boolean isPanning() {
        return panning;
    }

    void dragPan(double dragX, double dragY, Starfield starfield, float motionScale) {
        float nextPanX = Mth.clamp(panX + (float) (dragX / canvasScale), -PAN_LIMIT, PAN_LIMIT);
        float nextPanY = Mth.clamp(panY + (float) (dragY / canvasScale), -PAN_LIMIT, PAN_LIMIT);
        starfield.pan((nextPanX - panX) * motionScale, (nextPanY - panY) * motionScale);
        panX = nextPanX;
        panY = nextPanY;
    }

    List<ClipBand> clipBandsFor(long elapsed, double guiScale, OpeningPixel openingPixels) {
        if (elapsed >= EntranceTimeline.OPEN_DURATION) {
            return treeClipBands;
        }
        List<ClipBand> clipBands = new ArrayList<>();
        for (ClipBand band : openingPixels.bands()) {
            int left = (int) Math.ceil((canvasLeft + band.left() * canvasScale) * guiScale - 0.5);
            int top = (int) Math.ceil((canvasTop + band.top() * canvasScale) * guiScale - 0.5);
            int right = (int) Math.ceil((canvasLeft + band.right() * canvasScale) * guiScale - 0.5);
            int bottom = (int) Math.ceil((canvasTop + band.bottom() * canvasScale) * guiScale - 0.5);
            if (right > left && bottom > top) {
                clipBands.add(new ClipBand(left, top, right, bottom));
            }
        }
        return clipBands;
    }

    float canvasScale() {
        return canvasScale;
    }

    float canvasLeft() {
        return canvasLeft;
    }

    float canvasTop() {
        return canvasTop;
    }

    float contentZoom() {
        return contentZoom;
    }

    double localX(double screenX) {
        return (screenX - canvasLeft) / canvasScale;
    }

    double localY(double screenY) {
        return (screenY - canvasTop) / canvasScale;
    }

    float toCanvasX(int pixelX, double guiScale) {
        return (float) (pixelX / guiScale - canvasLeft) / canvasScale;
    }

    float toCanvasY(int pixelY, double guiScale) {
        return (float) (pixelY / guiScale - canvasTop) / canvasScale;
    }

    float deviceScale(Window window) {
        return canvasScale * (float) window.getGuiScale();
    }

    float treeX(float contentX, float deviceScale) {
        return snap(TREE_LEFT + panX + contentX * contentZoom, deviceScale);
    }

    float treeY(float contentY, float deviceScale) {
        return snap(TREE_TOP + panY + contentY * contentZoom, deviceScale);
    }

    boolean insideTree(double x, double y) {
        return TerminalPanel.contains(x, y, MAIN_X, MAIN_Y, MAIN_WIDTH, MAIN_HEIGHT, MAIN_SLANT);
    }

    private static float snap(float value, float deviceScale) {
        return Math.round(value * deviceScale) / deviceScale;
    }
}
