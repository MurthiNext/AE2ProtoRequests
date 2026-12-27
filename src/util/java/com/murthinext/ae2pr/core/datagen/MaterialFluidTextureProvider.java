package com.murthinext.ae2pr.core.datagen;

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.material.FluidTextures;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.minecraft.Util;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.data.ExistingFileHelper;

/**
 * 将声明了额外图层的材料流体烘焙为合成贴图：
 * 基础层按材料色着色，额外图层按原色依次叠加。
 * 输出帧序列与时间完全沿用基础贴图，额外图层缩放到同一循环周期。
 */
public final class MaterialFluidTextureProvider implements DataProvider {

    private final PackOutput output;
    private final ExistingFileHelper existingFileHelper;
    private final String modId;

    public MaterialFluidTextureProvider(PackOutput output, String modId, ExistingFileHelper existingFileHelper) {
        this.output = output;
        this.modId = modId;
        this.existingFileHelper = existingFileHelper;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Path directory = output.getOutputFolder(PackOutput.Target.RESOURCE_PACK)
                .resolve(modId)
                .resolve("textures")
                .resolve("block")
                .resolve("fluid");
        List<CompletableFuture<?>> tasks = new ArrayList<>();
        for (Material material : ModMaterials.ALL) {
            material.fluidTextures().filter(FluidTextures::layered).ifPresent(textures -> {
                AnimationImage still = read(textures.stillSource());
                AnimationImage flowing = read(textures.flowingSource());
                List<AnimationImage> overlays =
                        textures.extraLayers().stream().map(this::read).toList();
                addTexture(tasks, cache, directory, textures.fluidId() + "_still", still, overlays, material.argb(0));
                addTexture(tasks, cache, directory, textures.fluidId() + "_flow", flowing, overlays, material.argb(0));
                existingFileHelper.trackGenerated(
                        Ids.of("block/fluid/" + textures.fluidId() + "_still"),
                        PackType.CLIENT_RESOURCES,
                        ".png",
                        "textures");
                existingFileHelper.trackGenerated(
                        Ids.of("block/fluid/" + textures.fluidId() + "_flow"),
                        PackType.CLIENT_RESOURCES,
                        ".png",
                        "textures");
            });
        }
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new));
    }

    private void addTexture(
            List<CompletableFuture<?>> tasks,
            CachedOutput cache,
            Path directory,
            String name,
            AnimationImage base,
            List<AnimationImage> overlays,
            int tint) {
        BufferedImage image = compose(base, overlays, tint);
        tasks.add(writeImage(cache, directory.resolve(name + ".png"), image));
        if (base.frames().size() > 1) {
            tasks.add(
                    DataProvider.saveStable(cache, animation(base.frames()), directory.resolve(name + ".png.mcmeta")));
        }
    }

    private static JsonObject animation(List<DisplayFrame> frames) {
        int frameTime = frames.get(0).time();
        boolean uniform = frames.stream().allMatch(frame -> frame.time() == frameTime);
        JsonObject animation = new JsonObject();
        if (uniform) {
            animation.addProperty("frametime", frameTime);
        } else {
            JsonArray sequence = new JsonArray();
            for (int index = 0; index < frames.size(); index++) {
                JsonObject frame = new JsonObject();
                frame.addProperty("index", index);
                frame.addProperty("time", frames.get(index).time());
                sequence.add(frame);
            }
            animation.add("frames", sequence);
        }
        JsonObject root = new JsonObject();
        root.add("animation", animation);
        return root;
    }

    private AnimationImage read(ResourceLocation texture) {
        BufferedImage image = readImage(texture);
        int frameSize = Math.min(image.getWidth(), image.getHeight());
        if (image.getWidth() != frameSize) {
            throw new IllegalStateException("Fluid texture must be a vertical strip: " + texture);
        }
        int imageFrames = image.getHeight() / frameSize;
        List<DisplayFrame> frames = readFrames(texture, imageFrames);
        int totalTicks = frames.get(frames.size() - 1).startTick()
                + frames.get(frames.size() - 1).time();
        return new AnimationImage(image, frameSize, frames, totalTicks);
    }

    private List<DisplayFrame> readFrames(ResourceLocation texture, int imageFrames) {
        JsonObject animation = animation(texture);
        int defaultTime = animation == null ? 1 : GsonHelper.getAsInt(animation, "frametime", 1);
        List<DisplayFrame> frames = new ArrayList<>();
        if (animation != null && animation.has("frames")) {
            for (JsonElement element : GsonHelper.getAsJsonArray(animation, "frames")) {
                if (element.isJsonObject()) {
                    JsonObject entry = element.getAsJsonObject();
                    int index = GsonHelper.getAsInt(entry, "index");
                    int time = GsonHelper.getAsInt(entry, "time", defaultTime);
                    frames.add(new DisplayFrame(index, 0, time));
                } else {
                    frames.add(new DisplayFrame(element.getAsInt(), 0, defaultTime));
                }
            }
        } else {
            for (int index = 0; index < imageFrames; index++) {
                frames.add(new DisplayFrame(index, 0, defaultTime));
            }
        }
        List<DisplayFrame> timed = new ArrayList<>();
        int tick = 0;
        for (DisplayFrame frame : frames) {
            if (frame.index() < 0 || frame.index() >= imageFrames) {
                throw new IllegalStateException("Invalid frame index %d in %s".formatted(frame.index(), texture));
            }
            if (frame.time() < 1) {
                throw new IllegalStateException("Invalid frame time in " + texture);
            }
            timed.add(new DisplayFrame(frame.index(), tick, frame.time()));
            tick += frame.time();
        }
        return timed;
    }

    private BufferedImage readImage(ResourceLocation texture) {
        try (InputStream stream = existingFileHelper
                .getResource(texture, PackType.CLIENT_RESOURCES, ".png", "textures")
                .open()) {
            BufferedImage image = ImageIO.read(stream);
            if (image == null) {
                throw new IllegalStateException("Unreadable fluid texture: " + texture);
            }
            return image;
        } catch (IOException e) {
            throw new IllegalStateException("Missing fluid texture: " + texture, e);
        }
    }

    private JsonObject animation(ResourceLocation texture) {
        try (Reader reader = existingFileHelper
                .getResource(texture, PackType.CLIENT_RESOURCES, ".png.mcmeta", "textures")
                .openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            return root.has("animation") ? root.getAsJsonObject("animation") : null;
        } catch (FileNotFoundException e) {
            return null;
        } catch (IOException e) {
            throw new IllegalStateException("Unreadable animation metadata: " + texture, e);
        }
    }

    private static BufferedImage compose(AnimationImage base, List<AnimationImage> overlays, int tint) {
        int size = base.frameSize();
        List<DisplayFrame> frames = base.frames();
        BufferedImage output = new BufferedImage(size, frames.size() * size, BufferedImage.TYPE_INT_ARGB);
        int tintRed = (tint >> 16) & 0xFF;
        int tintGreen = (tint >> 8) & 0xFF;
        int tintBlue = tint & 0xFF;
        for (int index = 0; index < frames.size(); index++) {
            DisplayFrame frame = frames.get(index);
            int sourceY = frame.index() * size;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int pixel = base.image().getRGB(x, sourceY + y);
                    int alpha = pixel >>> 24;
                    int red = Math.round(((pixel >> 16) & 0xFF) * tintRed / 255.0F);
                    int green = Math.round(((pixel >> 8) & 0xFF) * tintGreen / 255.0F);
                    int blue = Math.round((pixel & 0xFF) * tintBlue / 255.0F);
                    for (AnimationImage overlay : overlays) {
                        int tick = frame.startTick() * overlay.totalTicks() / base.totalTicks();
                        DisplayFrame overlayFrame = overlay.frameAt(tick % overlay.totalTicks());
                        int overlayY = overlayFrame.index() * size;
                        int overlayPixel = overlay.image().getRGB(x, overlayY + y);
                        int opacity = overlayPixel >>> 24;
                        if (opacity == 0) {
                            continue;
                        }
                        float sourceAlpha = opacity / 255.0F;
                        float destAlpha = alpha / 255.0F;
                        float outAlpha = sourceAlpha + destAlpha * (1.0F - sourceAlpha);
                        red = Math.round(
                                (((overlayPixel >> 16) & 0xFF) * sourceAlpha + red * destAlpha * (1.0F - sourceAlpha))
                                        / outAlpha);
                        green = Math.round(
                                (((overlayPixel >> 8) & 0xFF) * sourceAlpha + green * destAlpha * (1.0F - sourceAlpha))
                                        / outAlpha);
                        blue = Math.round(
                                ((overlayPixel & 0xFF) * sourceAlpha + blue * destAlpha * (1.0F - sourceAlpha))
                                        / outAlpha);
                        alpha = Math.round(outAlpha * 255.0F);
                    }
                    output.setRGB(x, index * size + y, alpha << 24 | red << 16 | green << 8 | blue);
                }
            }
        }
        return output;
    }

    private static CompletableFuture<?> writeImage(CachedOutput cache, Path path, BufferedImage image) {
        return CompletableFuture.runAsync(
                () -> {
                    try {
                        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                        ImageIO.write(image, "png", buffer);
                        byte[] bytes = buffer.toByteArray();
                        cache.writeIfNeeded(path, bytes, Hashing.sha1().hashBytes(bytes));
                    } catch (IOException e) {
                        throw new IllegalStateException("Failed to write fluid texture: " + path, e);
                    }
                },
                Util.backgroundExecutor());
    }

    @Override
    public String getName() {
        return "Material Fluid Textures";
    }

    private record DisplayFrame(int index, int startTick, int time) {}

    private record AnimationImage(BufferedImage image, int frameSize, List<DisplayFrame> frames, int totalTicks) {

        DisplayFrame frameAt(int tick) {
            for (int index = frames.size() - 1; index >= 0; index--) {
                if (frames.get(index).startTick() <= tick) {
                    return frames.get(index);
                }
            }
            return frames.get(0);
        }
    }
}
