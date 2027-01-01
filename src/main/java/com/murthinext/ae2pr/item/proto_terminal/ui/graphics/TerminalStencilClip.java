package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

@OnlyIn(Dist.CLIENT)
public final class TerminalStencilClip implements AutoCloseable {

    @FunctionalInterface
    public interface MaskEmitter {
        void emit(VertexConsumer vertices, Matrix4f pose);
    }

    private final GuiGraphics graphics;
    private final boolean wasEnabled;
    private final int previousFunc;
    private final int previousRef;
    private final int previousValueMask;
    private final int previousWriteMask;
    private final int previousFail;
    private final int previousDepthFail;
    private final int previousDepthPass;
    private final int previousClearValue;

    private TerminalStencilClip(GuiGraphics graphics) {
        this.graphics = graphics;
        wasEnabled = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        previousFunc = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
        previousRef = GL11.glGetInteger(GL11.GL_STENCIL_REF);
        previousValueMask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK);
        previousWriteMask = GL11.glGetInteger(GL11.GL_STENCIL_WRITEMASK);
        previousFail = GL11.glGetInteger(GL11.GL_STENCIL_FAIL);
        previousDepthFail = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_FAIL);
        previousDepthPass = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_PASS);
        previousClearValue = GL11.glGetInteger(GL11.GL_STENCIL_CLEAR_VALUE);
    }

    public static TerminalStencilClip begin(GuiGraphics graphics, MaskEmitter maskEmitter) {
        graphics.flush();
        TerminalStencilClip scope = new TerminalStencilClip(graphics);
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthMask(false);
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0xFF);
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        RenderSystem.clearStencil(0);
        RenderSystem.clear(GL11.GL_STENCIL_BUFFER_BIT, false);
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        maskEmitter.emit(vertices, graphics.pose().last().pose());
        graphics.flush();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        RenderSystem.stencilMask(0x00);
        return scope;
    }

    @Override
    public void close() {
        graphics.flush();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.stencilMask(previousWriteMask);
        RenderSystem.stencilFunc(previousFunc, previousRef, previousValueMask);
        RenderSystem.stencilOp(previousFail, previousDepthFail, previousDepthPass);
        RenderSystem.clearStencil(previousClearValue);
        if (wasEnabled) {
            GL11.glEnable(GL11.GL_STENCIL_TEST);
        } else {
            GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
    }
}
