package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.renderer.NullPlatformSupport;
import com.github.weisj.jsvg.renderer.animation.AnimationState;
import com.github.weisj.jsvg.renderer.output.Output;
import com.github.weisj.jsvg.view.FloatSize;
import com.github.weisj.jsvg.view.ViewBox;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 基于 JSVG + {@link DynamicTexture} 的通用 SVG 渲染载体。
 *
 * <p>静态 SVG 仅光栅化一次；含 SMIL 动画的 SVG 在动画期间按时间轴刷新纹理，
 * 播完后自动冻结为静态 GPU 纹理并释放 CPU 侧位图缓存；当 {@code elapsedMillis} 回退时自动重播。
 */
@OnlyIn(Dist.CLIENT)
public final class SvgTexture implements AutoCloseable {

    private final SVGDocument document;
    private final ResourceLocation textureLocation;
    private final DynamicTexture texture;
    private final int pixelWidth;
    private final int pixelHeight;
    private final boolean animated;
    private final long animationEndMillis;

    private BufferedImage rasterImage;
    private int[] pixelBuffer;
    private long lastRenderedMillis = Long.MIN_VALUE;
    private boolean frozen;
    private boolean closed;

    public SvgTexture(SVGDocument document, ResourceLocation textureLocation, int pixelWidth, int pixelHeight) {
        RenderSystem.assertOnRenderThread();
        this.document = document;
        this.textureLocation = textureLocation;
        this.pixelWidth = Math.max(1, pixelWidth);
        this.pixelHeight = Math.max(1, pixelHeight);
        this.animated = document.isAnimated() && document.animation().endTime() > 0L;
        this.animationEndMillis = this.animated ? document.animation().endTime() : 0L;
        this.texture = new DynamicTexture(this.pixelWidth, this.pixelHeight, true);
        this.texture.setFilter(true, false);
        Minecraft.getInstance().getTextureManager().register(textureLocation, this.texture);
    }

    public static SVGDocument loadDocument(ResourceManager resourceManager, ResourceLocation location)
            throws IOException {
        Optional<Resource> resource = resourceManager.getResource(location);
        if (resource.isEmpty()) {
            throw new IOException("Missing SVG resource: " + location);
        }
        SVGLoader loader = new SVGLoader();
        try (InputStream stream = resource.get().open()) {
            SVGDocument document = loader.load(stream, null, LoaderContext.createDefault());
            if (document == null) {
                throw new IOException("Invalid SVG resource: " + location);
            }
            return document;
        }
    }

    public float aspectRatio() {
        FloatSize size = document.size();
        return size.height > 0.0F ? size.width / size.height : 1.0F;
    }

    public int pixelWidth() {
        return pixelWidth;
    }

    public int pixelHeight() {
        return pixelHeight;
    }

    public void render(
            GuiGraphics graphics, float x, float y, float width, float height, float opacity, long elapsedMillis) {
        if (closed || opacity <= 1.0F / 255.0F || width <= 0.0F || height <= 0.0F) {
            return;
        }
        updateFrame(elapsedMillis);

        float[] prevColor = RenderSystem.getShaderColor();
        float prevR = prevColor[0];
        float prevG = prevColor[1];
        float prevB = prevColor[2];
        float prevA = prevColor[3];
        float alpha = Mth.clamp(prevA * opacity, 0.0F, 1.0F);
        if (alpha <= 1.0F / 255.0F) {
            return;
        }

        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor(prevR, prevG, prevB, alpha);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(width / pixelWidth, height / pixelHeight, 1.0F);
        try {
            graphics.blit(
                    textureLocation,
                    0,
                    0,
                    pixelWidth,
                    pixelHeight,
                    0,
                    0,
                    pixelWidth,
                    pixelHeight,
                    pixelWidth,
                    pixelHeight);
            graphics.flush();
        } finally {
            graphics.pose().popPose();
            graphics.setColor(prevR, prevG, prevB, prevA);
        }
    }

    private void updateFrame(long elapsedMillis) {
        long targetMillis = animated ? Math.max(0L, Math.min(elapsedMillis, animationEndMillis)) : 0L;
        if (frozen && animated && targetMillis < lastRenderedMillis) {
            frozen = false;
        }
        if (frozen || targetMillis == lastRenderedMillis) {
            return;
        }
        rasterize(targetMillis);
        lastRenderedMillis = targetMillis;
        if (!animated || targetMillis >= animationEndMillis) {
            frozen = true;
            // 动画播放完毕后释放 CPU 侧缓冲，仅保留 GPU 静态纹理
            rasterImage = null;
            pixelBuffer = null;
        }
    }

    private void rasterize(long timestampMillis) {
        if (rasterImage == null) {
            rasterImage = new BufferedImage(pixelWidth, pixelHeight, BufferedImage.TYPE_INT_ARGB);
            pixelBuffer = ((DataBufferInt) rasterImage.getRaster().getDataBuffer()).getData();
        }
        Graphics2D g2d = rasterImage.createGraphics();
        try {
            g2d.setComposite(AlphaComposite.Clear);
            g2d.fillRect(0, 0, pixelWidth, pixelHeight);
            g2d.setComposite(AlphaComposite.SrcOver);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            AnimationState state = animated ? new AnimationState(0L, timestampMillis) : AnimationState.NO_ANIMATION;
            document.renderWithPlatform(
                    NullPlatformSupport.INSTANCE,
                    Output.createForGraphics(g2d),
                    new ViewBox(0.0F, 0.0F, pixelWidth, pixelHeight),
                    state);
        } finally {
            g2d.dispose();
        }

        NativeImage pixels = texture.getPixels();
        if (pixels == null) {
            return;
        }
        int index = 0;
        for (int row = 0; row < pixelHeight; row++) {
            for (int col = 0; col < pixelWidth; col++) {
                int argb = pixelBuffer[index++];
                // BufferedImage 为 ARGB，NativeImage 像素内存布局为 ABGR
                int abgr = (argb & 0xFF00FF00) | ((argb & 0x00FF0000) >>> 16) | ((argb & 0x000000FF) << 16);
                pixels.setPixelRGBA(col, row, abgr);
            }
        }
        texture.upload();
        texture.setFilter(true, false);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        rasterImage = null;
        pixelBuffer = null;
        Runnable release = () -> Minecraft.getInstance().getTextureManager().release(textureLocation);
        if (RenderSystem.isOnRenderThread()) {
            release.run();
        } else {
            RenderSystem.recordRenderCall(release::run);
        }
    }
}
