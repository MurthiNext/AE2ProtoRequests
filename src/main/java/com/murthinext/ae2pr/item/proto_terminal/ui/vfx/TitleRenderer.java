package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.view.FloatSize;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ShapeRenderer;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.SvgTexture;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 终端仿签名 SVG 标题渲染器
@OnlyIn(Dist.CLIENT)
public final class TitleRenderer {

    public static final String TEXT = "Proto Terminal";
    private static final ResourceLocation TITLE_SVG = Ids.of("gui/proto_terminal/title.svg");
    private static final ResourceLocation TITLE_TEXTURE = Ids.of("dynamic/proto_terminal_title");
    private static final int MIN_TEXTURE_WIDTH = 360;
    private static final int MAX_TEXTURE_WIDTH = 1080;

    private static final AtomicInteger documentVersion = new AtomicInteger();
    private static volatile SVGDocument cachedDocument;
    private static volatile boolean loadFailed;

    private static SvgTexture activeTexture;
    private static int activeVersion = -1;

    private TitleRenderer() {}

    public static void reload(ResourceManager resourceManager) {
        loadFailed = false;
        cachedDocument = load(resourceManager);
        documentVersion.incrementAndGet();
    }

    public static void release() {
        if (activeTexture != null) {
            activeTexture.close();
            activeTexture = null;
            activeVersion = -1;
        }
    }

    public static void render(
            GuiGraphics graphics, float x, float y, int width, int height, float slant, float opacity, long elapsed) {
        if (opacity <= 1.0F / 255.0F || elapsed < 0) {
            return;
        }
        SVGDocument document = resolveDocument();
        if (document == null) {
            return;
        }
        float padX = 9.0F;
        float padY = 2.5F;
        float availW = width - slant - padX * 2.0F;
        float availH = height - padY * 2.0F;
        if (availW <= 0.0F || availH <= 0.0F) {
            return;
        }
        FloatSize size = document.size();
        if (size.width <= 0.0F || size.height <= 0.0F) {
            return;
        }
        float fit = Math.min(availW / size.width, availH / size.height);
        float drawW = size.width * fit;
        float drawH = size.height * fit;
        float drawX = x + (width - drawW) * 0.5F;
        float drawY = y + (height - drawH) * 0.5F;

        float pixelSize = ShapeRenderer.pixelSize(graphics.pose().last().pose());
        float deviceRatio = pixelSize > 1.0E-5F ? 1.0F / pixelSize : 2.0F;
        // 按物理像素 2x 超采样光栅化，兼顾高分屏锐度与显存占用
        int targetW = Mth.clamp(Mth.ceil(drawW * deviceRatio * 1.5F), MIN_TEXTURE_WIDTH, MAX_TEXTURE_WIDTH);
        int targetH = Math.max(1, Math.round(targetW * (size.height / size.width)));

        SvgTexture texture = ensureTexture(document, targetW, targetH);
        texture.render(graphics, drawX, drawY, drawW, drawH, opacity, elapsed);
    }

    private static SvgTexture ensureTexture(SVGDocument document, int targetW, int targetH) {
        int currentVersion = documentVersion.get();
        boolean resolutionDrifted = activeTexture != null
                && (Math.abs(activeTexture.pixelWidth() - targetW) > activeTexture.pixelWidth() / 4
                        || Math.abs(activeTexture.pixelHeight() - targetH) > activeTexture.pixelHeight() / 4);
        if (activeTexture == null || activeVersion != currentVersion || resolutionDrifted) {
            if (activeTexture != null) {
                activeTexture.close();
            }
            activeTexture = new SvgTexture(document, TITLE_TEXTURE, targetW, targetH);
            activeVersion = currentVersion;
        }
        return activeTexture;
    }

    private static SVGDocument resolveDocument() {
        SVGDocument current = cachedDocument;
        if (current != null || loadFailed) {
            return current;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getResourceManager() == null) {
            return null;
        }
        SVGDocument loaded = load(minecraft.getResourceManager());
        cachedDocument = loaded;
        loadFailed = loaded == null;
        documentVersion.incrementAndGet();
        return loaded;
    }

    private static SVGDocument load(ResourceManager resourceManager) {
        try {
            return SvgTexture.loadDocument(resourceManager, TITLE_SVG);
        } catch (IOException | RuntimeException exception) {
            ae2pr.LOGGER.error("Failed to load proto terminal title SVG resource: {}", TITLE_SVG, exception);
            return null;
        }
    }
}
