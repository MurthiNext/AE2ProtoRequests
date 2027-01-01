package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.render.GuiPixelUtils;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.third_party.jsvg.SvgDocument;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 源始终端 SVG 资产注册表：统一管理加载、光栅化纹理缓存、资源重载与显存释放。
 */
@OnlyIn(Dist.CLIENT)
public enum TerminalSvg {
    TITLE("title", 360, 1080, 1.5F),
    CLOSE("close", 96),
    BACK("back", 96),
    DOCUMENT("document", 96),
    DOCUMENT_HOVER("document_hover", 96),
    DOCUMENT_LOCKED("document_locked", 96),
    DOCUMENT_LOCKED_HOVER("document_locked_hover", 96),
    CHECKMARK("checkmark", 64),
    RESULT_ARROW("result_arrow", 64),
    ADVANCE_MARKER("advance_marker", 64),
    TOOL_SPINNER("tool_spinner", 48),
    TOOL_RUNNING_DOTS("tool_running_dots", 72);

    private static final String SVG_PREFIX = "textures/gui/proto_terminal/";
    private static final String TEXTURE_PREFIX = "dynamic/proto_terminal/";

    private final ResourceLocation svgLocation;
    private final ResourceLocation textureLocation;
    private final int minWidth;
    private final int maxWidth;
    private final float oversample;
    private final AtomicInteger documentVersion = new AtomicInteger();

    private volatile SvgDocument cachedDocument;
    private volatile boolean loadFailed;
    private SvgTexture activeTexture;
    private int activeVersion = -1;

    TerminalSvg(String name, int fixedWidth) {
        this(name, fixedWidth, fixedWidth, 0.0F);
    }

    TerminalSvg(String name, int minWidth, int maxWidth, float oversample) {
        this.svgLocation = Ids.of(SVG_PREFIX + name + ".svg");
        this.textureLocation = Ids.of(TEXTURE_PREFIX + name);
        this.minWidth = minWidth;
        this.maxWidth = maxWidth;
        this.oversample = oversample;
    }

    public static void reload(ResourceManager resourceManager) {
        for (TerminalSvg asset : values()) {
            asset.loadFailed = false;
            asset.cachedDocument = asset.load(resourceManager);
            asset.documentVersion.incrementAndGet();
        }
    }

    public static void release() {
        for (TerminalSvg asset : values()) {
            asset.releaseTexture();
        }
    }

    public void render(
            GuiGraphics graphics, float x, float y, float width, float height, float opacity, long elapsedMillis) {
        if (opacity <= 1.0F / 255.0F || width <= 0.0F || height <= 0.0F || elapsedMillis < 0L) {
            return;
        }
        float deviceScale = GuiPixelUtils.deviceScale(graphics);
        float snappedX = GuiPixelUtils.snap(x, deviceScale);
        float snappedY = GuiPixelUtils.snap(y, deviceScale);
        float snappedWidth = GuiPixelUtils.snapLength(width, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        SvgTexture texture = resolveTexture(graphics, snappedWidth);
        if (texture != null) {
            texture.render(graphics, snappedX, snappedY, snappedWidth, snappedHeight, opacity, elapsedMillis);
        }
    }

    public void render(
            GuiGraphics graphics, float x, float y, float width, float height, int tintColor, long elapsedMillis) {
        if (ColorUtils.alpha(tintColor) <= 1 || width <= 0.0F || height <= 0.0F || elapsedMillis < 0L) {
            return;
        }
        float deviceScale = GuiPixelUtils.deviceScale(graphics);
        float snappedX = GuiPixelUtils.snap(x, deviceScale);
        float snappedY = GuiPixelUtils.snap(y, deviceScale);
        float snappedWidth = GuiPixelUtils.snapLength(width, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        SvgTexture texture = resolveTexture(graphics, snappedWidth);
        if (texture != null) {
            texture.render(graphics, snappedX, snappedY, snappedWidth, snappedHeight, tintColor, elapsedMillis);
        }
    }

    public void renderCentered(
            GuiGraphics graphics,
            float centerX,
            float centerY,
            float width,
            float height,
            float opacity,
            long elapsedMillis) {
        render(graphics, centerX - width * 0.5F, centerY - height * 0.5F, width, height, opacity, elapsedMillis);
    }

    public void renderCentered(
            GuiGraphics graphics,
            float centerX,
            float centerY,
            float width,
            float height,
            int tintColor,
            long elapsedMillis) {
        render(graphics, centerX - width * 0.5F, centerY - height * 0.5F, width, height, tintColor, elapsedMillis);
    }

    public void renderFit(
            GuiGraphics graphics,
            float x,
            float y,
            float boxWidth,
            float boxHeight,
            float opacity,
            long elapsedMillis) {
        if (opacity <= 1.0F / 255.0F || boxWidth <= 0.0F || boxHeight <= 0.0F || elapsedMillis < 0L) {
            return;
        }
        SvgDocument document = resolveDocument();
        if (document == null) {
            return;
        }
        float docW = document.width();
        float docH = document.height();
        if (docW <= 0.0F || docH <= 0.0F) {
            return;
        }
        float fit = Math.min(boxWidth / docW, boxHeight / docH);
        float drawW = docW * fit;
        float drawH = docH * fit;
        float drawX = x + (boxWidth - drawW) * 0.5F;
        float drawY = y + (boxHeight - drawH) * 0.5F;
        float deviceScale = GuiPixelUtils.deviceScale(graphics);
        float snappedX = GuiPixelUtils.snap(drawX, deviceScale);
        float snappedY = GuiPixelUtils.snap(drawY, deviceScale);
        float snappedWidth = GuiPixelUtils.snapLength(drawW, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(drawH, deviceScale);
        SvgTexture texture = ensureTexture(document, targetWidth(graphics, snappedWidth), docW, docH);
        texture.render(graphics, snappedX, snappedY, snappedWidth, snappedHeight, opacity, elapsedMillis);
    }

    private SvgTexture resolveTexture(GuiGraphics graphics, float drawWidth) {
        SvgDocument document = resolveDocument();
        if (document == null) {
            return null;
        }
        float docW = document.width();
        float docH = document.height();
        if (docW <= 0.0F || docH <= 0.0F) {
            return null;
        }
        return ensureTexture(document, targetWidth(graphics, drawWidth), docW, docH);
    }

    private int targetWidth(GuiGraphics graphics, float drawWidth) {
        if (minWidth >= maxWidth) {
            return minWidth;
        }
        float pixelSize = ShapeRenderer.pixelSize(graphics.pose().last().pose());
        float deviceRatio = pixelSize > 1.0E-5F ? 1.0F / pixelSize : 2.0F;
        return Mth.clamp(Mth.ceil(drawWidth * deviceRatio * oversample), minWidth, maxWidth);
    }

    private SvgTexture ensureTexture(SvgDocument document, int targetW, float docW, float docH) {
        int targetH = Math.max(1, Math.round(targetW * (docH / docW)));
        int currentVersion = documentVersion.get();
        boolean resolutionDrifted = minWidth < maxWidth
                && activeTexture != null
                && (Math.abs(activeTexture.pixelWidth() - targetW) > activeTexture.pixelWidth() / 4
                        || Math.abs(activeTexture.pixelHeight() - targetH) > activeTexture.pixelHeight() / 4);
        if (activeTexture == null || activeVersion != currentVersion || resolutionDrifted) {
            releaseTexture();
            activeTexture = new SvgTexture(document, textureLocation, targetW, targetH);
            activeVersion = currentVersion;
        }
        return activeTexture;
    }

    private void releaseTexture() {
        if (activeTexture != null) {
            activeTexture.close();
            activeTexture = null;
            activeVersion = -1;
        }
    }

    private SvgDocument resolveDocument() {
        SvgDocument current = cachedDocument;
        if (current != null || loadFailed) {
            return current;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getResourceManager() == null) {
            return null;
        }
        SvgDocument loaded = load(minecraft.getResourceManager());
        cachedDocument = loaded;
        loadFailed = loaded == null;
        documentVersion.incrementAndGet();
        return loaded;
    }

    private SvgDocument load(ResourceManager resourceManager) {
        try {
            return SvgTexture.loadDocument(resourceManager, svgLocation);
        } catch (IOException | RuntimeException exception) {
            ae2pr.LOGGER.error("Failed to load proto terminal SVG resource: {}", svgLocation, exception);
            return null;
        }
    }
}
