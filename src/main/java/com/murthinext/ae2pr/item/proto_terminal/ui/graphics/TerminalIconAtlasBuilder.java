package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.murthinext.ae2pr.third_party.jsvg.SvgDocument;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

final class TerminalIconAtlasBuilder {

    private static final int ICON_SCALE = 12;
    private static final int ATLAS_WIDTH = 1024;
    private static final int ATLAS_GAP = 4;
    private static final int TITLE_FRAME_WIDTH = 640;
    private static final int TITLE_COLUMNS = 3;
    private static final float TITLE_FPS = 24.0F;
    private static final float SDF_RANGE = 4.0F;
    private static final float DIAGONAL = (float) Math.sqrt(2.0D);
    private static final float INF = 1.0E9F;

    private TerminalIconAtlasBuilder() {}

    static SvgDocument loadDocument(ResourceManager resourceManager, ResourceLocation location) throws IOException {
        Optional<Resource> resource = resourceManager.getResource(location);
        if (resource.isEmpty()) {
            throw new IOException("Missing SVG resource: " + location);
        }
        try (InputStream stream = resource.get().open()) {
            return SvgDocument.load(stream);
        }
    }

    static TerminalIconAtlasData.Bundle build(Map<TerminalSvg, SvgDocument> documents) {
        TerminalIconAtlasData.SdfAtlas sdf = buildSdfAtlas(documents);
        TerminalIconAtlasData.DocumentAtlas documentAtlas = buildDocumentAtlas(documents);
        TerminalIconAtlasData.TitleAtlas titleAtlas = buildTitleAtlas(documents);
        return new TerminalIconAtlasData.Bundle(sdf, documentAtlas, titleAtlas);
    }

    private static TerminalIconAtlasData.SdfAtlas buildSdfAtlas(Map<TerminalSvg, SvgDocument> documents) {
        List<AtlasEntry> entries = new ArrayList<>();
        for (TerminalSvg asset : TerminalSvg.values()) {
            if (asset.kind() != TerminalSvg.Kind.SDF_ICON) {
                continue;
            }
            SvgDocument document = documents.get(asset);
            if (document == null) {
                continue;
            }
            int width = iconWidth(document);
            int height = iconHeight(document);
            BufferedImage image = rasterize(document, width, height, 0L, false);
            entries.add(new AtlasEntry(asset, width, height, encodeSdf(image, width, height)));
        }
        return packSdf(entries);
    }

    private static TerminalIconAtlasData.DocumentAtlas buildDocumentAtlas(Map<TerminalSvg, SvgDocument> documents) {
        List<AtlasEntry> entries = new ArrayList<>();
        for (TerminalSvg asset : TerminalSvg.values()) {
            if (asset.kind() != TerminalSvg.Kind.DOCUMENT_ICON) {
                continue;
            }
            SvgDocument document = documents.get(asset);
            if (document == null) {
                continue;
            }
            int width = iconWidth(document);
            int height = iconHeight(document);
            BufferedImage image = rasterize(document, width, height, 0L, false);
            entries.add(new AtlasEntry(asset, width, height, imagePixels(image)));
        }
        return packDocuments(entries);
    }

    private static TerminalIconAtlasData.TitleAtlas buildTitleAtlas(Map<TerminalSvg, SvgDocument> documents) {
        SvgDocument document = documents.get(TerminalSvg.TITLE);
        if (document == null) {
            return new TerminalIconAtlasData.TitleAtlas(
                    1, 1, new int[1], 1.0F, 1.0F, 0L, new TerminalIconAtlasData.UvRect[0]);
        }
        float docWidth = document.width();
        float docHeight = document.height();
        int frameWidth = TITLE_FRAME_WIDTH;
        int frameHeight = Math.max(1, Math.round(frameWidth * (docHeight / Math.max(1.0F, docWidth))));
        boolean animated = document.isAnimated() && document.animationEndMillis() > 0L;
        long endMillis = animated ? document.animationEndMillis() : 0L;
        int frameCount;
        if (animated && endMillis < Long.MAX_VALUE) {
            frameCount = Math.max(2, (int) Math.ceil(endMillis * TITLE_FPS / 1000.0D) + 1);
        } else if (animated) {
            frameCount = Math.max(2, (int) Math.ceil(TITLE_FPS * 1.2F));
        } else {
            frameCount = 1;
        }
        int columns = Math.min(frameCount, TITLE_COLUMNS);
        int rows = (frameCount + columns - 1) / columns;
        int atlasWidth = columns * frameWidth + (columns - 1) * ATLAS_GAP;
        int atlasHeight = rows * frameHeight + (rows - 1) * ATLAS_GAP;
        int[] pixels = new int[atlasWidth * atlasHeight];
        TerminalIconAtlasData.UvRect[] frames = new TerminalIconAtlasData.UvRect[frameCount];
        for (int i = 0; i < frameCount; i++) {
            int column = i % columns;
            int row = i / columns;
            int x = column * (frameWidth + ATLAS_GAP);
            int y = row * (frameHeight + ATLAS_GAP);
            long timeMillis = animated
                    ? (endMillis < Long.MAX_VALUE
                            ? Math.round(endMillis * (i / (double) (frameCount - 1)))
                            : Math.round(i * 1000.0D / TITLE_FPS))
                    : 0L;
            BufferedImage image = rasterize(document, frameWidth, frameHeight, timeMillis, animated);
            copyImage(image, pixels, atlasWidth, x, y);
            frames[i] = new TerminalIconAtlasData.UvRect(
                    x / (float) atlasWidth,
                    y / (float) atlasHeight,
                    (x + frameWidth) / (float) atlasWidth,
                    (y + frameHeight) / (float) atlasHeight);
        }
        return new TerminalIconAtlasData.TitleAtlas(
                atlasWidth, atlasHeight, pixels, docWidth, docHeight, endMillis, frames);
    }

    private static int iconWidth(SvgDocument document) {
        return Math.max(1, Math.round(document.width() * ICON_SCALE));
    }

    private static int iconHeight(SvgDocument document) {
        return Math.max(1, Math.round(document.height() * ICON_SCALE));
    }

    private static TerminalIconAtlasData.SdfAtlas packSdf(List<AtlasEntry> entries) {
        Layout layout = pack(entries);
        int[] pixels = new int[layout.width * layout.height];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = 0xFF000000;
        }
        Map<TerminalSvg, TerminalIconAtlasData.UvRect> regions = new EnumMap<>(TerminalSvg.class);
        for (PlacedEntry placed : layout.entries) {
            copyImage(
                    placed.entry.pixels,
                    placed.entry.width,
                    placed.entry.height,
                    pixels,
                    layout.width,
                    placed.x,
                    placed.y);
            regions.put(
                    placed.entry.asset,
                    new TerminalIconAtlasData.UvRect(
                            placed.x / (float) layout.width,
                            placed.y / (float) layout.height,
                            (placed.x + placed.entry.width) / (float) layout.width,
                            (placed.y + placed.entry.height) / (float) layout.height));
        }
        return new TerminalIconAtlasData.SdfAtlas(layout.width, layout.height, pixels, regions);
    }

    private static TerminalIconAtlasData.DocumentAtlas packDocuments(List<AtlasEntry> entries) {
        Layout layout = pack(entries);
        int[] pixels = new int[layout.width * layout.height];
        Map<TerminalSvg, TerminalIconAtlasData.UvRect> regions = new EnumMap<>(TerminalSvg.class);
        for (PlacedEntry placed : layout.entries) {
            copyImage(
                    placed.entry.pixels,
                    placed.entry.width,
                    placed.entry.height,
                    pixels,
                    layout.width,
                    placed.x,
                    placed.y);
            regions.put(
                    placed.entry.asset,
                    new TerminalIconAtlasData.UvRect(
                            placed.x / (float) layout.width,
                            placed.y / (float) layout.height,
                            (placed.x + placed.entry.width) / (float) layout.width,
                            (placed.y + placed.entry.height) / (float) layout.height));
        }
        return new TerminalIconAtlasData.DocumentAtlas(layout.width, layout.height, pixels, regions);
    }

    private static Layout pack(List<AtlasEntry> entries) {
        List<PlacedEntry> placedEntries = new ArrayList<>();
        int cursorX = 0;
        int cursorY = 0;
        int rowHeight = 0;
        int maxHeight = 1;
        for (AtlasEntry entry : entries) {
            if (cursorX > 0 && cursorX + entry.width > ATLAS_WIDTH) {
                cursorX = 0;
                cursorY += rowHeight + ATLAS_GAP;
                rowHeight = 0;
            }
            placedEntries.add(new PlacedEntry(entry, cursorX, cursorY));
            cursorX += entry.width + ATLAS_GAP;
            rowHeight = Math.max(rowHeight, entry.height);
            maxHeight = Math.max(maxHeight, cursorY + rowHeight);
        }
        return new Layout(ATLAS_WIDTH, maxHeight, placedEntries);
    }

    private static BufferedImage rasterize(
            SvgDocument document, int width, int height, long timeMillis, boolean animated) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Clear);
            graphics.fillRect(0, 0, width, height);
            graphics.setComposite(AlphaComposite.SrcOver);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            if (animated) {
                document.render(graphics, 0.0F, 0.0F, width, height, timeMillis);
            } else {
                document.render(graphics, 0.0F, 0.0F, width, height);
            }
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static int[] imagePixels(BufferedImage image) {
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private static int[] encodeSdf(BufferedImage image, int width, int height) {
        int[] source = imagePixels(image);
        boolean[] inside = new boolean[width * height];
        for (int i = 0; i < inside.length; i++) {
            inside[i] = (source[i] >>> 24) >= 128;
        }
        float[] distanceToOutside = distanceTransform(inside, width, height, true);
        float[] distanceToInside = distanceTransform(inside, width, height, false);
        int[] encoded = new int[width * height];
        for (int i = 0; i < encoded.length; i++) {
            float signedDistance = inside[i] ? distanceToOutside[i] : -distanceToInside[i];
            float normalized = 0.5F + signedDistance / (2.0F * SDF_RANGE);
            int value = Math.max(0, Math.min(255, Math.round(normalized * 255.0F)));
            encoded[i] = 0xFF000000 | (value << 16) | (value << 8) | value;
        }
        return encoded;
    }

    private static float[] distanceTransform(boolean[] inside, int width, int height, boolean insideToOutside) {
        int size = width * height;
        float[] distance = new float[size];
        for (int i = 0; i < size; i++) {
            distance[i] = inside[i] == insideToOutside ? INF : 0.0F;
        }
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int index = row + x;
                float best = distance[index];
                if (x > 0) {
                    best = Math.min(best, distance[index - 1] + 1.0F);
                }
                if (y > 0) {
                    int above = index - width;
                    best = Math.min(best, distance[above] + 1.0F);
                    if (x > 0) {
                        best = Math.min(best, distance[above - 1] + DIAGONAL);
                    }
                    if (x + 1 < width) {
                        best = Math.min(best, distance[above + 1] + DIAGONAL);
                    }
                }
                distance[index] = best;
            }
        }
        for (int y = height - 1; y >= 0; y--) {
            int row = y * width;
            for (int x = width - 1; x >= 0; x--) {
                int index = row + x;
                float best = distance[index];
                if (x + 1 < width) {
                    best = Math.min(best, distance[index + 1] + 1.0F);
                }
                if (y + 1 < height) {
                    int below = index + width;
                    best = Math.min(best, distance[below] + 1.0F);
                    if (x > 0) {
                        best = Math.min(best, distance[below - 1] + DIAGONAL);
                    }
                    if (x + 1 < width) {
                        best = Math.min(best, distance[below + 1] + DIAGONAL);
                    }
                }
                distance[index] = best;
            }
        }
        return distance;
    }

    private static void copyImage(BufferedImage image, int[] target, int targetWidth, int offsetX, int offsetY) {
        copyImage(imagePixels(image), image.getWidth(), image.getHeight(), target, targetWidth, offsetX, offsetY);
    }

    private static void copyImage(
            int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int offsetX, int offsetY) {
        for (int row = 0; row < sourceHeight; row++) {
            System.arraycopy(source, row * sourceWidth, target, (offsetY + row) * targetWidth + offsetX, sourceWidth);
        }
    }

    private record AtlasEntry(TerminalSvg asset, int width, int height, int[] pixels) {}

    private record PlacedEntry(AtlasEntry entry, int x, int y) {}

    private record Layout(int width, int height, List<PlacedEntry> entries) {}
}
