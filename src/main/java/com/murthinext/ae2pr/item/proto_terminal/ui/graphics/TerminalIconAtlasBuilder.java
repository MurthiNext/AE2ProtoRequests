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
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

final class TerminalIconAtlasBuilder {

    private static final int ICON_SCALE = 12;
    private static final int RGBA_PADDING = 8;
    private static final int SDF_ICON_SCALE = 4;
    private static final int SDF_PADDING = 8;
    private static final int SDF_OVERSAMPLE = 4;
    private static final int ATLAS_WIDTH = 1024;
    private static final int ATLAS_GAP = 4;
    private static final int TITLE_FRAME_WIDTH = 640;
    private static final int TITLE_COLUMNS = 3;
    private static final float TITLE_FPS = 24.0F;
    private static final float SDF_RANGE = 8.0F;
    private static final double INF = 1.0E9D;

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

    static TerminalIconAtlasData.UploadBundle build(Map<TerminalSvg, SvgDocument> documents) {
        PackedAtlas sdf = buildSdfAtlas(documents);
        PackedAtlas documentAtlas = buildDocumentAtlas(documents);
        BuiltTitle titleAtlas = buildTitleAtlas(documents);
        TerminalIconAtlasData.Metadata metadata = new TerminalIconAtlasData.Metadata(
                sdf.regions,
                documentAtlas.regions,
                titleAtlas.docWidth,
                titleAtlas.docHeight,
                titleAtlas.animationEndMillis,
                titleAtlas.frames);
        return new TerminalIconAtlasData.UploadBundle(metadata, sdf.image, documentAtlas.image, titleAtlas.image);
    }

    private static PackedAtlas buildSdfAtlas(Map<TerminalSvg, SvgDocument> documents) {
        List<AtlasEntry> entries = new ArrayList<>();
        for (TerminalSvg asset : TerminalSvg.values()) {
            if (asset.kind() != TerminalSvg.Kind.SDF_ICON) {
                continue;
            }
            SvgDocument document = documents.get(asset);
            if (document == null) {
                continue;
            }
            int innerWidth = scaledSize(document.width(), SDF_ICON_SCALE);
            int innerHeight = scaledSize(document.height(), SDF_ICON_SCALE);
            int width = innerWidth + SDF_PADDING * 2;
            int height = innerHeight + SDF_PADDING * 2;
            entries.add(new AtlasEntry(
                    asset,
                    width,
                    height,
                    SDF_PADDING,
                    SDF_PADDING,
                    innerWidth,
                    innerHeight,
                    buildSdfPixels(document, innerWidth, innerHeight)));
        }
        return packEntries(entries, 0xFF000000);
    }

    private static PackedAtlas buildDocumentAtlas(Map<TerminalSvg, SvgDocument> documents) {
        List<AtlasEntry> entries = new ArrayList<>();
        for (TerminalSvg asset : TerminalSvg.values()) {
            if (asset.kind() != TerminalSvg.Kind.DOCUMENT_ICON) {
                continue;
            }
            SvgDocument document = documents.get(asset);
            if (document == null) {
                continue;
            }
            int innerWidth = scaledSize(document.width(), ICON_SCALE);
            int innerHeight = scaledSize(document.height(), ICON_SCALE);
            int width = innerWidth + RGBA_PADDING * 2;
            int height = innerHeight + RGBA_PADDING * 2;
            BufferedImage image = rasterize(
                    document, width, height, RGBA_PADDING, RGBA_PADDING, innerWidth, innerHeight, 0L, false, true);
            entries.add(new AtlasEntry(
                    asset, width, height, RGBA_PADDING, RGBA_PADDING, innerWidth, innerHeight, imagePixels(image)));
        }
        return packEntries(entries, 0x00000000);
    }

    private static BuiltTitle buildTitleAtlas(Map<TerminalSvg, SvgDocument> documents) {
        SvgDocument document = documents.get(TerminalSvg.TITLE);
        if (document == null) {
            return new BuiltTitle(
                    new TerminalIconAtlasData.ImageData(1, 1, new int[1]),
                    1.0F,
                    1.0F,
                    0L,
                    new TerminalIconAtlasData.UvRect[0]);
        }
        float docWidth = document.width();
        float docHeight = document.height();
        int innerWidth = TITLE_FRAME_WIDTH;
        int innerHeight = Math.max(1, Math.round(innerWidth * (docHeight / Math.max(1.0F, docWidth))));
        int frameWidth = innerWidth + RGBA_PADDING * 2;
        int frameHeight = innerHeight + RGBA_PADDING * 2;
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
            BufferedImage image = rasterize(
                    document,
                    frameWidth,
                    frameHeight,
                    RGBA_PADDING,
                    RGBA_PADDING,
                    innerWidth,
                    innerHeight,
                    timeMillis,
                    animated,
                    true);
            copyImage(image, pixels, atlasWidth, x, y);
            frames[i] = new TerminalIconAtlasData.UvRect(
                    (x + RGBA_PADDING) / (float) atlasWidth,
                    (y + RGBA_PADDING) / (float) atlasHeight,
                    (x + RGBA_PADDING + innerWidth) / (float) atlasWidth,
                    (y + RGBA_PADDING + innerHeight) / (float) atlasHeight);
        }
        return new BuiltTitle(
                new TerminalIconAtlasData.ImageData(atlasWidth, atlasHeight, pixels),
                docWidth,
                docHeight,
                endMillis,
                frames);
    }

    private static int scaledSize(float dimension, int scale) {
        return Math.max(1, Math.round(dimension * scale));
    }

    private static PackedAtlas packEntries(List<AtlasEntry> entries, int clearColor) {
        Layout layout = pack(entries);
        int[] pixels = new int[layout.width * layout.height];
        if (clearColor != 0) {
            Arrays.fill(pixels, clearColor);
        }
        Map<TerminalSvg, TerminalIconAtlasData.UvRect> regions = new EnumMap<>(TerminalSvg.class);
        for (PlacedEntry placed : layout.entries) {
            AtlasEntry entry = placed.entry;
            copyImage(entry.pixels, entry.width, entry.height, pixels, layout.width, placed.x, placed.y);
            regions.put(
                    entry.asset,
                    new TerminalIconAtlasData.UvRect(
                            (placed.x + entry.padX) / (float) layout.width,
                            (placed.y + entry.padY) / (float) layout.height,
                            (placed.x + entry.padX + entry.innerWidth) / (float) layout.width,
                            (placed.y + entry.padY + entry.innerHeight) / (float) layout.height));
        }
        return new PackedAtlas(new TerminalIconAtlasData.ImageData(layout.width, layout.height, pixels), regions);
    }

    private static Layout pack(List<AtlasEntry> entries) {
        List<PlacedEntry> placedEntries = new ArrayList<>();
        int cursorX = 0;
        int cursorY = 0;
        int rowHeight = 0;
        int maxWidth = 1;
        int maxHeight = 1;
        for (AtlasEntry entry : entries) {
            if (cursorX > 0 && cursorX + entry.width > ATLAS_WIDTH) {
                cursorX = 0;
                cursorY += rowHeight + ATLAS_GAP;
                rowHeight = 0;
            }
            placedEntries.add(new PlacedEntry(entry, cursorX, cursorY));
            maxWidth = Math.max(maxWidth, cursorX + entry.width);
            cursorX += entry.width + ATLAS_GAP;
            rowHeight = Math.max(rowHeight, entry.height);
            maxHeight = Math.max(maxHeight, cursorY + rowHeight);
        }
        return new Layout(maxWidth, maxHeight, placedEntries);
    }

    private static BufferedImage rasterize(
            SvgDocument document,
            int imageWidth,
            int imageHeight,
            int offsetX,
            int offsetY,
            int drawWidth,
            int drawHeight,
            long timeMillis,
            boolean animated,
            boolean premultiplied) {
        int imageType = premultiplied ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_INT_ARGB;
        BufferedImage image = new BufferedImage(imageWidth, imageHeight, imageType);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Clear);
            graphics.fillRect(0, 0, imageWidth, imageHeight);
            graphics.setComposite(AlphaComposite.SrcOver);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            if (animated) {
                document.render(graphics, offsetX, offsetY, drawWidth, drawHeight, timeMillis);
            } else {
                document.render(graphics, offsetX, offsetY, drawWidth, drawHeight);
            }
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static int[] imagePixels(BufferedImage image) {
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private static int[] buildSdfPixels(SvgDocument document, int innerWidth, int innerHeight) {
        int outWidth = innerWidth + SDF_PADDING * 2;
        int outHeight = innerHeight + SDF_PADDING * 2;
        int hiWidth = outWidth * SDF_OVERSAMPLE;
        int hiHeight = outHeight * SDF_OVERSAMPLE;
        BufferedImage hiImage = rasterize(
                document,
                hiWidth,
                hiHeight,
                SDF_PADDING * SDF_OVERSAMPLE,
                SDF_PADDING * SDF_OVERSAMPLE,
                innerWidth * SDF_OVERSAMPLE,
                innerHeight * SDF_OVERSAMPLE,
                0L,
                false,
                false);
        int[] source = imagePixels(hiImage);
        boolean[] inside = new boolean[hiWidth * hiHeight];
        for (int i = 0; i < inside.length; i++) {
            inside[i] = (source[i] >>> 24) >= 128;
        }
        double[] distToOutside = squaredEuclideanDistance(inside, hiWidth, hiHeight, true);
        double[] distToInside = squaredEuclideanDistance(inside, hiWidth, hiHeight, false);
        int[] encoded = new int[outWidth * outHeight];
        double invSamples = 1.0D / (SDF_OVERSAMPLE * SDF_OVERSAMPLE);
        double hiRange = SDF_RANGE * SDF_OVERSAMPLE;
        for (int y = 0; y < outHeight; y++) {
            int hiBaseY = y * SDF_OVERSAMPLE;
            for (int x = 0; x < outWidth; x++) {
                int hiBaseX = x * SDF_OVERSAMPLE;
                double sum = 0.0D;
                for (int oy = 0; oy < SDF_OVERSAMPLE; oy++) {
                    int row = (hiBaseY + oy) * hiWidth + hiBaseX;
                    for (int ox = 0; ox < SDF_OVERSAMPLE; ox++) {
                        int idx = row + ox;
                        double sd = inside[idx]
                                ? Math.sqrt(distToOutside[idx]) - 0.5D
                                : -(Math.sqrt(distToInside[idx]) - 0.5D);
                        sum += sd;
                    }
                }
                double normalized = 0.5D + (sum * invSamples) / (2.0D * hiRange);
                int value = Math.max(0, Math.min(255, (int) Math.round(normalized * 255.0D)));
                encoded[y * outWidth + x] = 0xFF000000 | (value << 16) | (value << 8) | value;
            }
        }
        return encoded;
    }

    private static double[] squaredEuclideanDistance(boolean[] inside, int width, int height, boolean insideToOutside) {
        int maxDim = Math.max(width, height);
        double[] f = new double[maxDim];
        double[] d = new double[maxDim];
        int[] v = new int[maxDim];
        double[] z = new double[maxDim + 1];
        double[] grid = new double[width * height];

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                f[y] = inside[y * width + x] == insideToOutside ? INF : 0.0D;
            }
            edt1d(f, d, v, z, height);
            for (int y = 0; y < height; y++) {
                grid[y * width + x] = d[y];
            }
        }

        double[] result = new double[width * height];
        for (int y = 0; y < height; y++) {
            int row = y * width;
            System.arraycopy(grid, row, f, 0, width);
            edt1d(f, d, v, z, width);
            System.arraycopy(d, 0, result, row, width);
        }
        return result;
    }

    private static void edt1d(double[] f, double[] d, int[] v, double[] z, int n) {
        int k = -1;
        for (int q = 0; q < n; q++) {
            double fq = f[q];
            if (fq >= INF) {
                continue;
            }
            if (k < 0) {
                k = 0;
                v[0] = q;
                z[0] = Double.NEGATIVE_INFINITY;
                z[1] = Double.POSITIVE_INFINITY;
                continue;
            }
            double s = ((fq + (double) q * q) - (f[v[k]] + (double) v[k] * v[k])) / (2.0D * (q - v[k]));
            while (k > 0 && s <= z[k]) {
                k--;
                s = ((fq + (double) q * q) - (f[v[k]] + (double) v[k] * v[k])) / (2.0D * (q - v[k]));
            }
            k++;
            v[k] = q;
            z[k] = s;
            z[k + 1] = Double.POSITIVE_INFINITY;
        }
        if (k < 0) {
            Arrays.fill(d, 0, n, INF);
            return;
        }
        int idx = 0;
        for (int q = 0; q < n; q++) {
            while (z[idx + 1] < q) {
                idx++;
            }
            double dx = q - v[idx];
            d[q] = dx * dx + f[v[idx]];
        }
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

    private record PackedAtlas(
            TerminalIconAtlasData.ImageData image, Map<TerminalSvg, TerminalIconAtlasData.UvRect> regions) {}

    private record BuiltTitle(
            TerminalIconAtlasData.ImageData image,
            float docWidth,
            float docHeight,
            long animationEndMillis,
            TerminalIconAtlasData.UvRect[] frames) {}

    private record AtlasEntry(
            TerminalSvg asset,
            int width,
            int height,
            int padX,
            int padY,
            int innerWidth,
            int innerHeight,
            int[] pixels) {}

    private record PlacedEntry(AtlasEntry entry, int x, int y) {}

    private record Layout(int width, int height, List<PlacedEntry> entries) {}
}
