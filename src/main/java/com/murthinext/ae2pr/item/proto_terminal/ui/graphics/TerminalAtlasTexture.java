package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

@OnlyIn(Dist.CLIENT)
final class TerminalAtlasTexture extends AbstractTexture {

    TerminalAtlasTexture(ResourceLocation location, int width, int height, int[] argb, boolean mipmap) {
        RenderSystem.assertOnRenderThread();
        int maxLevel = 0;
        if (mipmap) {
            while ((width >> (maxLevel + 1)) > 0 && (height >> (maxLevel + 1)) > 0) {
                maxLevel++;
            }
        }
        TextureUtil.prepareImage(NativeImage.InternalGlFormat.RGBA, getId(), maxLevel, width, height);
        NativeImage image = new NativeImage(width, height, false);
        try {
            int index = 0;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int color = argb[index++];
                    int abgr = (color & 0xFF00FF00) | ((color & 0x00FF0000) >>> 16) | ((color & 0x000000FF) << 16);
                    image.setPixelRGBA(x, y, abgr);
                }
            }
            GlStateManager._bindTexture(getId());
            image.upload(0, 0, 0, false);
            if (mipmap) {
                GlStateManager._bindTexture(getId());
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            }
            setFilter(true, mipmap);
        } finally {
            image.close();
        }
        Minecraft.getInstance().getTextureManager().register(location, this);
    }

    @Override
    public void load(ResourceManager resourceManager) {}

    @Override
    public void close() {
        releaseId();
    }
}
