package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.murthinext.ae2pr.ae2pr;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

@OnlyIn(Dist.CLIENT)
public final class TerminalFramebuffer {

    private static final int TARGET_SAMPLES = 4;

    private static int width;
    private static int height;
    private static int samples;
    private static int msaaFbo = -1;
    private static int msaaColorRbo = -1;
    private static int msaaDepthStencilRbo = -1;
    private static int resolveFbo = -1;
    private static int resolveColorTex = -1;
    private static int singleDepthStencilRbo = -1;
    private static boolean unavailable;
    private static boolean capturing;

    private TerminalFramebuffer() {}

    public static boolean isCapturing() {
        return capturing;
    }

    public static Scope begin(GuiGraphics graphics) {
        RenderSystem.assertOnRenderThread();
        graphics.flush();
        if (capturing || unavailable) {
            return Scope.INACTIVE;
        }
        Window window = Minecraft.getInstance().getWindow();
        int targetWidth = window.getWidth();
        int targetHeight = window.getHeight();
        if (targetWidth <= 0 || targetHeight <= 0 || !ensureAllocated(targetWidth, targetHeight)) {
            return Scope.INACTIVE;
        }

        int previousDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] previousViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, previousViewport);
        boolean wasScissored = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int[] previousScissor = new int[4];
        if (wasScissored) {
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, previousScissor);
        }
        boolean wasMultisample = GL11.glIsEnabled(GL13.GL_MULTISAMPLE);

        Scope scope = new Scope(
                graphics,
                previousDrawFbo,
                previousReadFbo,
                previousViewport,
                wasScissored,
                previousScissor,
                wasMultisample);
        try {
            capturing = true;
            int renderFbo = samples > 1 ? msaaFbo : resolveFbo;
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, renderFbo);
            GlStateManager._viewport(0, 0, width, height);
            if (samples > 1) {
                GL11.glEnable(GL13.GL_MULTISAMPLE);
            }
            if (wasScissored) {
                RenderSystem.disableScissor();
            }
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.stencilMask(0xFF);
            RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
            RenderSystem.clearDepth(1.0D);
            RenderSystem.clearStencil(0);
            RenderSystem.clear(
                    GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_STENCIL_BUFFER_BIT, Minecraft.ON_OSX);
            if (wasScissored) {
                RenderSystem.enableScissor(
                        previousScissor[0], previousScissor[1], previousScissor[2], previousScissor[3]);
            }
            return scope;
        } catch (Throwable throwable) {
            scope.close();
            throw throwable;
        }
    }

    public static void release() {
        Runnable task = TerminalFramebuffer::destroyBuffers;
        if (RenderSystem.isOnRenderThread()) {
            task.run();
        } else {
            RenderSystem.recordRenderCall(task::run);
        }
    }

    private static boolean ensureAllocated(int targetWidth, int targetHeight) {
        if (resolveFbo >= 0 && width == targetWidth && height == targetHeight) {
            return true;
        }
        destroyBuffers();
        int maxTextureSize = RenderSystem.maxSupportedTextureSize();
        if (targetWidth > maxTextureSize || targetHeight > maxTextureSize) {
            unavailable = true;
            return false;
        }

        int previousDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        try {
            int maxSamples = Math.max(0, GL11.glGetInteger(GL30.GL_MAX_SAMPLES));
            int requestedSamples = Math.min(TARGET_SAMPLES, maxSamples);
            if (requestedSamples >= 2 && allocateMultisample(targetWidth, targetHeight, requestedSamples)) {
                width = targetWidth;
                height = targetHeight;
                samples = requestedSamples;
                return true;
            }
            destroyBuffers();
            if (allocateSingleSample(targetWidth, targetHeight)) {
                width = targetWidth;
                height = targetHeight;
                samples = 1;
                return true;
            }
            destroyBuffers();
            unavailable = true;
            ae2pr.LOGGER.warn("Failed to allocate proto terminal offscreen framebuffer, falling back to main target");
            return false;
        } finally {
            restoreFramebufferBinding(previousDrawFbo, previousReadFbo);
        }
    }

    private static boolean allocateMultisample(int targetWidth, int targetHeight, int sampleCount) {
        if (!allocateResolveColorTarget(targetWidth, targetHeight, false)) {
            return false;
        }
        msaaFbo = GlStateManager.glGenFramebuffers();
        msaaColorRbo = GlStateManager.glGenRenderbuffers();
        msaaDepthStencilRbo = GlStateManager.glGenRenderbuffers();

        GlStateManager._glBindRenderbuffer(GL30.GL_RENDERBUFFER, msaaColorRbo);
        GL30.glRenderbufferStorageMultisample(
                GL30.GL_RENDERBUFFER, sampleCount, GL11.GL_RGBA8, targetWidth, targetHeight);
        GlStateManager._glBindRenderbuffer(GL30.GL_RENDERBUFFER, msaaDepthStencilRbo);
        GL30.glRenderbufferStorageMultisample(
                GL30.GL_RENDERBUFFER, sampleCount, GL30.GL_DEPTH24_STENCIL8, targetWidth, targetHeight);
        GlStateManager._glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, msaaFbo);
        GlStateManager._glFramebufferRenderbuffer(
                GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_RENDERBUFFER, msaaColorRbo);
        GlStateManager._glFramebufferRenderbuffer(
                GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL30.GL_RENDERBUFFER, msaaDepthStencilRbo);
        return GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE;
    }

    private static boolean allocateSingleSample(int targetWidth, int targetHeight) {
        return allocateResolveColorTarget(targetWidth, targetHeight, true);
    }

    private static boolean allocateResolveColorTarget(int targetWidth, int targetHeight, boolean attachDepthStencil) {
        resolveColorTex = TextureUtil.generateTextureId();
        GlStateManager._bindTexture(resolveColorTex);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texImage2D(
                GL11.GL_TEXTURE_2D,
                0,
                GL11.GL_RGBA8,
                targetWidth,
                targetHeight,
                0,
                GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE,
                (IntBuffer) null);
        GlStateManager._bindTexture(0);

        resolveFbo = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, resolveFbo);
        GlStateManager._glFramebufferTexture2D(
                GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, resolveColorTex, 0);

        if (attachDepthStencil) {
            singleDepthStencilRbo = GlStateManager.glGenRenderbuffers();
            GlStateManager._glBindRenderbuffer(GL30.GL_RENDERBUFFER, singleDepthStencilRbo);
            GlStateManager._glRenderbufferStorage(
                    GL30.GL_RENDERBUFFER, GL30.GL_DEPTH24_STENCIL8, targetWidth, targetHeight);
            GlStateManager._glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);
            GlStateManager._glFramebufferRenderbuffer(
                    GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL30.GL_RENDERBUFFER, singleDepthStencilRbo);
        }
        return GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE;
    }

    private static void destroyBuffers() {
        RenderSystem.assertOnRenderThreadOrInit();
        if (msaaDepthStencilRbo >= 0) {
            GlStateManager._glDeleteRenderbuffers(msaaDepthStencilRbo);
            msaaDepthStencilRbo = -1;
        }
        if (msaaColorRbo >= 0) {
            GlStateManager._glDeleteRenderbuffers(msaaColorRbo);
            msaaColorRbo = -1;
        }
        if (msaaFbo >= 0) {
            GlStateManager._glDeleteFramebuffers(msaaFbo);
            msaaFbo = -1;
        }
        if (singleDepthStencilRbo >= 0) {
            GlStateManager._glDeleteRenderbuffers(singleDepthStencilRbo);
            singleDepthStencilRbo = -1;
        }
        if (resolveColorTex >= 0) {
            TextureUtil.releaseTextureId(resolveColorTex);
            resolveColorTex = -1;
        }
        if (resolveFbo >= 0) {
            GlStateManager._glDeleteFramebuffers(resolveFbo);
            resolveFbo = -1;
        }
        width = 0;
        height = 0;
        samples = 0;
    }

    private static void restoreFramebufferBinding(int drawFbo, int readFbo) {
        if (drawFbo == readFbo) {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, drawFbo);
        } else {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
        }
    }

    private static void compositeToCurrentTarget(float opacity) {
        float clamped = Mth.clamp(opacity, 0.0F, 1.0F);
        if (clamped <= 1.0F / 255.0F || resolveColorTex < 0) {
            return;
        }
        Window window = Minecraft.getInstance().getWindow();
        double guiScale = Math.max(1.0E-4D, window.getGuiScale());
        float orthoWidth = (float) (width / guiScale);
        float orthoHeight = (float) (height / guiScale);

        float[] prevColor = RenderSystem.getShaderColor();
        float prevR = prevColor[0];
        float prevG = prevColor[1];
        float prevB = prevColor[2];
        float prevA = prevColor[3];

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        // 离屏缓冲已保存预乘 Alpha，合成时按预乘公式叠加并统一应用淡出透明度
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, resolveColorTex);
        try {
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            buffer.vertex(0.0D, 0.0D, 0.0D)
                    .color(clamped, clamped, clamped, clamped)
                    .uv(0.0F, 1.0F)
                    .endVertex();
            buffer.vertex(0.0D, orthoHeight, 0.0D)
                    .color(clamped, clamped, clamped, clamped)
                    .uv(0.0F, 0.0F)
                    .endVertex();
            buffer.vertex(orthoWidth, orthoHeight, 0.0D)
                    .color(clamped, clamped, clamped, clamped)
                    .uv(1.0F, 0.0F)
                    .endVertex();
            buffer.vertex(orthoWidth, 0.0D, 0.0D)
                    .color(clamped, clamped, clamped, clamped)
                    .uv(1.0F, 1.0F)
                    .endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.setShaderColor(prevR, prevG, prevB, prevA);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    public static final class Scope implements AutoCloseable {

        private static final Scope INACTIVE = new Scope();

        private final GuiGraphics graphics;
        private final boolean active;
        private final int previousDrawFbo;
        private final int previousReadFbo;
        private final int[] previousViewport;
        private final boolean wasScissored;
        private final int[] previousScissor;
        private final boolean wasMultisample;
        private boolean closed;

        private Scope() {
            this.graphics = null;
            this.active = false;
            this.previousDrawFbo = 0;
            this.previousReadFbo = 0;
            this.previousViewport = null;
            this.wasScissored = false;
            this.previousScissor = null;
            this.wasMultisample = false;
        }

        private Scope(
                GuiGraphics graphics,
                int previousDrawFbo,
                int previousReadFbo,
                int[] previousViewport,
                boolean wasScissored,
                int[] previousScissor,
                boolean wasMultisample) {
            this.graphics = graphics;
            this.active = true;
            this.previousDrawFbo = previousDrawFbo;
            this.previousReadFbo = previousReadFbo;
            this.previousViewport = previousViewport;
            this.wasScissored = wasScissored;
            this.previousScissor = previousScissor;
            this.wasMultisample = wasMultisample;
        }

        public boolean isActive() {
            return active;
        }

        public void finishAndComposite(float opacity) {
            if (!active || closed) {
                return;
            }
            graphics.flush();
            if (samples > 1) {
                RenderSystem.disableScissor();
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, msaaFbo);
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, resolveFbo);
                GlStateManager._glBlitFrameBuffer(
                        0, 0, width, height, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            }
            restoreTarget();
            compositeToCurrentTarget(opacity);
        }

        @Override
        public void close() {
            if (!active || closed) {
                return;
            }
            graphics.flush();
            restoreTarget();
        }

        private void restoreTarget() {
            closed = true;
            capturing = false;
            if (!wasMultisample) {
                GL11.glDisable(GL13.GL_MULTISAMPLE);
            }
            restoreFramebufferBinding(previousDrawFbo, previousReadFbo);
            GlStateManager._viewport(
                    previousViewport[0], previousViewport[1], previousViewport[2], previousViewport[3]);
            if (wasScissored) {
                RenderSystem.enableScissor(
                        previousScissor[0], previousScissor[1], previousScissor[2], previousScissor[3]);
            } else {
                RenderSystem.disableScissor();
            }
        }
    }
}
