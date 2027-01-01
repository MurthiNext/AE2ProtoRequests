package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.util.ColorUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class TerminalIconRenderer extends RenderStateShard {

    private static final ResourceLocation SDF_ATLAS_LOCATION = Ids.of("dynamic/proto_terminal/icons_sdf");
    private static final ResourceLocation DOCUMENT_ATLAS_LOCATION = Ids.of("dynamic/proto_terminal/icons_document");
    private static final ResourceLocation TITLE_ATLAS_LOCATION = Ids.of("dynamic/proto_terminal/title_frames");
    private static final VertexFormat FORMAT = new VertexFormat(ImmutableMap.of(
            "Position", DefaultVertexFormat.ELEMENT_POSITION,
            "Color", DefaultVertexFormat.ELEMENT_COLOR,
            "UV0", DefaultVertexFormat.ELEMENT_UV0));
    private static ShaderInstance sdfShader;
    private static ShaderInstance colorShader;
    private static final RenderType SDF_ICONS = RenderType.create(
            "ae2pr_terminal_icon_sdf",
            FORMAT,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> sdfShader))
                    .setTextureState(new TextureStateShard(SDF_ATLAS_LOCATION, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));
    private static final RenderType DOCUMENT_ICONS = RenderType.create(
            "ae2pr_terminal_icon_document",
            FORMAT,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> colorShader))
                    .setTextureState(new TextureStateShard(DOCUMENT_ATLAS_LOCATION, true, true))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));
    private static final RenderType TITLE_FRAMES = RenderType.create(
            "ae2pr_terminal_title_frames",
            FORMAT,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> colorShader))
                    .setTextureState(new TextureStateShard(TITLE_ATLAS_LOCATION, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    private static TerminalIconAtlasData.Bundle uploadedData;
    private static int uploadedVersion = -1;
    private static boolean registered;

    private TerminalIconRenderer() {
        super("ae2pr_terminal_icon", () -> {}, () -> {});
    }

    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), Ids.of("terminal_icon_sdf"), FORMAT),
                    loaded -> sdfShader = loaded);
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), Ids.of("terminal_icon_rgba"), FORMAT),
                    loaded -> colorShader = loaded);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to register proto terminal icon shaders", exception);
        }
    }

    public static boolean isReady() {
        return sdfShader != null && colorShader != null;
    }

    static void ensureAtlases(TerminalIconAtlasData.Bundle data, int version) {
        if (data == null || !isReady()) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        if (version == uploadedVersion && uploadedData == data) {
            return;
        }
        releaseAtlases();
        TerminalIconAtlasData.SdfAtlas sdf = data.sdf();
        new TerminalAtlasTexture(SDF_ATLAS_LOCATION, sdf.width(), sdf.height(), sdf.pixels(), false);
        TerminalIconAtlasData.DocumentAtlas documents = data.documents();
        new TerminalAtlasTexture(
                DOCUMENT_ATLAS_LOCATION, documents.width(), documents.height(), documents.pixels(), true);
        TerminalIconAtlasData.TitleAtlas title = data.title();
        new TerminalAtlasTexture(TITLE_ATLAS_LOCATION, title.width(), title.height(), title.pixels(), false);
        registered = true;
        uploadedData = data;
        uploadedVersion = version;
    }

    public static void releaseAtlases() {
        uploadedData = null;
        uploadedVersion = -1;
        if (!registered) {
            return;
        }
        registered = false;
        Runnable release = () -> {
            TextureManager textureManager = Minecraft.getInstance().getTextureManager();
            textureManager.release(SDF_ATLAS_LOCATION);
            textureManager.release(DOCUMENT_ATLAS_LOCATION);
            textureManager.release(TITLE_ATLAS_LOCATION);
        };
        if (RenderSystem.isOnRenderThread()) {
            release.run();
        } else {
            RenderSystem.recordRenderCall(release::run);
        }
    }

    static void renderSdf(
            GuiGraphics graphics,
            TerminalIconAtlasData.UvRect uv,
            float x,
            float y,
            float width,
            float height,
            int color) {
        render(graphics, SDF_ICONS, uv, x, y, width, height, color);
    }

    static void renderDocument(
            GuiGraphics graphics,
            TerminalIconAtlasData.UvRect uv,
            float x,
            float y,
            float width,
            float height,
            int color) {
        render(graphics, DOCUMENT_ICONS, uv, x, y, width, height, color);
    }

    static void renderTitle(
            GuiGraphics graphics,
            TerminalIconAtlasData.UvRect uv,
            float x,
            float y,
            float width,
            float height,
            int color) {
        render(graphics, TITLE_FRAMES, uv, x, y, width, height, color);
    }

    private static void render(
            GuiGraphics graphics,
            RenderType renderType,
            TerminalIconAtlasData.UvRect uv,
            float x,
            float y,
            float width,
            float height,
            int color) {
        float alpha = ColorUtils.alpha(color) / 255.0F;
        if (alpha <= 1.0F / 255.0F || width <= 0.0F || height <= 0.0F) {
            return;
        }
        float red = ColorUtils.red(color) / 255.0F;
        float green = ColorUtils.green(color) / 255.0F;
        float blue = ColorUtils.blue(color) / 255.0F;
        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(renderType);
        vertices.vertex(pose, x, y, 0.0F)
                .color(red, green, blue, alpha)
                .uv(uv.u0(), uv.v0())
                .endVertex();
        vertices.vertex(pose, x, y + height, 0.0F)
                .color(red, green, blue, alpha)
                .uv(uv.u0(), uv.v1())
                .endVertex();
        vertices.vertex(pose, x + width, y + height, 0.0F)
                .color(red, green, blue, alpha)
                .uv(uv.u1(), uv.v1())
                .endVertex();
        vertices.vertex(pose, x + width, y, 0.0F)
                .color(red, green, blue, alpha)
                .uv(uv.u1(), uv.v0())
                .endVertex();
        TerminalPanel.flushIfImmediate(graphics);
    }
}
