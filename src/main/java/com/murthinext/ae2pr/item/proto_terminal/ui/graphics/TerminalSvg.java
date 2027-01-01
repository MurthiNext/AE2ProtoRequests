package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.render.GuiPixelUtils;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.third_party.jsvg.SvgDocument;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/**
 * 源始终端图形资产注册表：静态图标走 SDF/RGBA 图集，标题帧走预烘焙图集，动画图标走程序化绘制。
 */
@OnlyIn(Dist.CLIENT)
public enum TerminalSvg {
    TITLE("title", Kind.TITLE),
    CLOSE("close", Kind.SDF_ICON),
    BACK("back", Kind.SDF_ICON),
    DOCUMENT("document", Kind.DOCUMENT_ICON),
    DOCUMENT_HOVER("document_hover", Kind.DOCUMENT_ICON),
    DOCUMENT_LOCKED("document_locked", Kind.DOCUMENT_ICON),
    DOCUMENT_LOCKED_HOVER("document_locked_hover", Kind.DOCUMENT_ICON),
    CHECKMARK("checkmark", Kind.SDF_ICON),
    RESULT_ARROW("result_arrow", Kind.SDF_ICON),
    ADVANCE_MARKER("advance_marker", Kind.SDF_ICON),
    TOOL_SPINNER("tool_spinner", Kind.SPINNER),
    TOOL_RUNNING_DOTS("tool_running_dots", Kind.RUNNING_DOTS);

    enum Kind {
        TITLE,
        SDF_ICON,
        DOCUMENT_ICON,
        SPINNER,
        RUNNING_DOTS
    }

    private static final String SVG_PREFIX = "textures/gui/proto_terminal/";

    private static volatile TerminalIconAtlasData.Bundle atlasData;
    private static final AtomicInteger atlasVersion = new AtomicInteger();

    private final ResourceLocation svgLocation;
    private final Kind kind;

    TerminalSvg(String name, Kind kind) {
        this.svgLocation = Ids.of(SVG_PREFIX + name + ".svg");
        this.kind = kind;
    }

    Kind kind() {
        return kind;
    }

    public static void reload(ResourceManager resourceManager) {
        Map<TerminalSvg, SvgDocument> documents = new EnumMap<>(TerminalSvg.class);
        for (TerminalSvg asset : values()) {
            if (asset.kind == Kind.SPINNER || asset.kind == Kind.RUNNING_DOTS) {
                continue;
            }
            SvgDocument document = asset.load(resourceManager);
            if (document != null) {
                documents.put(asset, document);
            }
        }
        try {
            atlasData = TerminalIconAtlasBuilder.build(documents);
            atlasVersion.incrementAndGet();
        } catch (RuntimeException exception) {
            ae2pr.LOGGER.error("Failed to build proto terminal icon atlases", exception);
        }
    }

    public static void release() {
        TerminalIconRenderer.releaseAtlases();
    }

    public void render(
            GuiGraphics graphics, float x, float y, float width, float height, float opacity, long elapsedMillis) {
        if (opacity <= 1.0F / 255.0F || width <= 0.0F || height <= 0.0F || elapsedMillis < 0L) {
            return;
        }
        renderInternal(graphics, x, y, width, height, ColorUtils.withAlpha(0xFFFFFF, opacity), opacity, elapsedMillis);
    }

    public void render(
            GuiGraphics graphics, float x, float y, float width, float height, int tintColor, long elapsedMillis) {
        if (ColorUtils.alpha(tintColor) <= 1 || width <= 0.0F || height <= 0.0F || elapsedMillis < 0L) {
            return;
        }
        float opacity = ColorUtils.alpha(tintColor) / 255.0F;
        renderInternal(graphics, x, y, width, height, tintColor, opacity, elapsedMillis);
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
        if (kind != Kind.TITLE
                || opacity <= 1.0F / 255.0F
                || boxWidth <= 0.0F
                || boxHeight <= 0.0F
                || elapsedMillis < 0L) {
            return;
        }
        TerminalIconAtlasData.Bundle data = resolveAtlasData();
        if (data == null || !TerminalIconRenderer.isReady() || data.title().frames().length == 0) {
            return;
        }
        TerminalIconAtlasData.TitleAtlas title = data.title();
        float docW = title.docWidth();
        float docH = title.docHeight();
        if (docW <= 0.0F || docH <= 0.0F) {
            return;
        }
        float fit = Math.min(boxWidth / docW, boxHeight / docH);
        float drawW = docW * fit;
        float drawH = docH * fit;
        float drawX = x + (boxWidth - drawW) * 0.5F;
        float drawY = y + (boxHeight - drawH) * 0.5F;
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX = GuiPixelUtils.snapX(pose, drawX);
        float snappedY = GuiPixelUtils.snapY(pose, drawY);
        float snappedWidth = GuiPixelUtils.snapLength(drawW, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(drawH, deviceScale);
        TerminalIconRenderer.ensureAtlases(data, atlasVersion.get());
        TerminalIconAtlasData.UvRect[] frames = title.frames();
        int frameIndex = titleFrame(title, elapsedMillis, frames.length);
        TerminalIconRenderer.renderTitle(
                graphics,
                frames[frameIndex],
                snappedX,
                snappedY,
                snappedWidth,
                snappedHeight,
                ColorUtils.withAlpha(0xFFFFFF, opacity));
    }

    private void renderInternal(
            GuiGraphics graphics,
            float x,
            float y,
            float width,
            float height,
            int color,
            float opacity,
            long elapsedMillis) {
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        float snappedWidth = GuiPixelUtils.snapLength(width, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        switch (kind) {
            case SPINNER ->
                TerminalAnimatedIcons.renderSpinner(
                        graphics, snappedX, snappedY, snappedWidth, snappedHeight, opacity, elapsedMillis);
            case RUNNING_DOTS ->
                TerminalAnimatedIcons.renderRunningDots(
                        graphics, snappedX, snappedY, snappedWidth, snappedHeight, opacity, elapsedMillis);
            case SDF_ICON, DOCUMENT_ICON ->
                renderAtlasIcon(graphics, snappedX, snappedY, snappedWidth, snappedHeight, color);
            case TITLE ->
                renderTitleFrame(graphics, snappedX, snappedY, snappedWidth, snappedHeight, color, elapsedMillis);
        }
    }

    private void renderAtlasIcon(GuiGraphics graphics, float x, float y, float width, float height, int color) {
        TerminalIconAtlasData.Bundle data = resolveAtlasData();
        if (data == null || !TerminalIconRenderer.isReady()) {
            return;
        }
        TerminalIconRenderer.ensureAtlases(data, atlasVersion.get());
        if (kind == Kind.SDF_ICON) {
            TerminalIconAtlasData.UvRect uv = data.sdf().regions().get(this);
            if (uv != null) {
                TerminalIconRenderer.renderSdf(graphics, uv, x, y, width, height, color);
            }
            return;
        }
        TerminalIconAtlasData.UvRect uv = data.documents().regions().get(this);
        if (uv != null) {
            TerminalIconRenderer.renderDocument(graphics, uv, x, y, width, height, color);
        }
    }

    private void renderTitleFrame(
            GuiGraphics graphics, float x, float y, float width, float height, int color, long elapsedMillis) {
        TerminalIconAtlasData.Bundle data = resolveAtlasData();
        if (data == null || !TerminalIconRenderer.isReady() || data.title().frames().length == 0) {
            return;
        }
        TerminalIconRenderer.ensureAtlases(data, atlasVersion.get());
        TerminalIconAtlasData.TitleAtlas title = data.title();
        TerminalIconAtlasData.UvRect[] frames = title.frames();
        int frameIndex = titleFrame(title, elapsedMillis, frames.length);
        TerminalIconRenderer.renderTitle(graphics, frames[frameIndex], x, y, width, height, color);
    }

    private static int titleFrame(TerminalIconAtlasData.TitleAtlas title, long elapsedMillis, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        long endMillis = title.animationEndMillis();
        if (endMillis <= 0L || endMillis == Long.MAX_VALUE) {
            long period = 1200L;
            long wrapped = Math.max(0L, elapsedMillis) % period;
            return (int) Math.min(frameCount - 1, wrapped * frameCount / period);
        }
        long clamped = Math.max(0L, Math.min(elapsedMillis, endMillis));
        return (int) Math.round(clamped * (frameCount - 1) / (double) endMillis);
    }

    private static TerminalIconAtlasData.Bundle resolveAtlasData() {
        TerminalIconAtlasData.Bundle current = atlasData;
        if (current != null) {
            return current;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getResourceManager() == null) {
            return null;
        }
        reload(minecraft.getResourceManager());
        return atlasData;
    }

    private SvgDocument load(ResourceManager resourceManager) {
        try {
            return TerminalIconAtlasBuilder.loadDocument(resourceManager, svgLocation);
        } catch (IOException | RuntimeException exception) {
            ae2pr.LOGGER.error("Failed to load proto terminal SVG resource: {}", svgLocation, exception);
            return null;
        }
    }
}
