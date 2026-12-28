package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.List;

final class GaussianBlurFilter {

    enum EdgeMode {
        DUPLICATE,
        WRAP,
        NONE
    }

    static final class BlurStep {
        final float stdDevX;
        final float stdDevY;
        final EdgeMode edgeMode;
        final boolean sourceAlpha;

        BlurStep(float stdDevX, float stdDevY, EdgeMode edgeMode, boolean sourceAlpha) {
            this.stdDevX = stdDevX;
            this.stdDevY = stdDevY;
            this.edgeMode = edgeMode;
            this.sourceAlpha = sourceAlpha;
        }
    }

    private static final double SQRT_2_PI = Math.sqrt(2.0 * Math.PI);
    private static final double THREE_QUARTER_SQRT_2_PI = 0.75 * SQRT_2_PI;
    private static final double BOX_BLUR_THRESHOLD = 2.0;

    private final Length x;
    private final Length y;
    private final Length width;
    private final Length height;
    private final boolean filterObjectBoundingBox;
    private final boolean primitiveObjectBoundingBox;
    private final List<BlurStep> steps;

    GaussianBlurFilter(
            Length x,
            Length y,
            Length width,
            Length height,
            boolean filterObjectBoundingBox,
            boolean primitiveObjectBoundingBox,
            List<BlurStep> steps) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.filterObjectBoundingBox = filterObjectBoundingBox;
        this.primitiveObjectBoundingBox = primitiveObjectBoundingBox;
        this.steps = steps;
    }

    boolean isEffective() {
        return !steps.isEmpty();
    }

    void renderFiltered(
            Graphics2D target, RenderState state, SvgNode node, SvgStyle.Resolved inheritedStyle, float opacity) {
        Rectangle2D objectBounds = node.objectBounds(state, inheritedStyle);
        if (objectBounds == null || objectBounds.isEmpty()) {
            return;
        }
        Rectangle2D filterRegion = computeFilterRegion(state, objectBounds);
        Rectangle2D clipBounds = target.getClipBounds();
        if (clipBounds != null) {
            filterRegion = filterRegion.createIntersection(clipBounds);
        }
        if (filterRegion.isEmpty()) {
            return;
        }

        AffineTransform currentTransform = target.getTransform();
        Rectangle2D deviceBounds = transformBounds(currentTransform, filterRegion);
        int devX = (int) Math.floor(deviceBounds.getMinX());
        int devY = (int) Math.floor(deviceBounds.getMinY());
        int devW = (int) Math.ceil(deviceBounds.getMaxX()) - devX;
        int devH = (int) Math.ceil(deviceBounds.getMaxY()) - devY;
        if (devW <= 0 || devH <= 0) {
            return;
        }

        // 在预乘 Alpha 缓冲中执行滤波，避免透明边界混出暗边
        BufferedImage buffer = new BufferedImage(devW, devH, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D offscreen = buffer.createGraphics();
        try {
            offscreen.setRenderingHints(target.getRenderingHints());
            AffineTransform offTransform = AffineTransform.getTranslateInstance(-devX, -devY);
            offTransform.concatenate(currentTransform);
            offscreen.setTransform(offTransform);
            node.renderUnfiltered(offscreen, state, inheritedStyle, 1.0F);
        } finally {
            offscreen.dispose();
        }

        int[] pixels = ((DataBufferInt) buffer.getRaster().getDataBuffer()).getData();
        if (isCompletelyTransparent(pixels)) {
            return;
        }

        double scaleX = Math.hypot(currentTransform.getScaleX(), currentTransform.getShearY());
        double scaleY = Math.hypot(currentTransform.getScaleY(), currentTransform.getShearX());

        for (BlurStep step : steps) {
            if (step.sourceAlpha) {
                for (int i = 0; i < pixels.length; i++) {
                    pixels[i] &= 0xFF000000;
                }
            }
            double sigmaX = step.stdDevX;
            double sigmaY = step.stdDevY;
            if (primitiveObjectBoundingBox) {
                sigmaX *= objectBounds.getWidth();
                sigmaY *= objectBounds.getHeight();
            }
            sigmaX *= scaleX;
            sigmaY *= scaleY;
            if (sigmaX > 0.0 || sigmaY > 0.0) {
                applyBlur(pixels, devW, devH, sigmaX, sigmaY, step.edgeMode);
            }
        }

        AffineTransform savedTransform = target.getTransform();
        Composite savedComposite = target.getComposite();
        try {
            target.setTransform(new AffineTransform());
            if (opacity < 1.0F) {
                target.setComposite(deriveOpacity(savedComposite, opacity));
            }
            target.drawImage(buffer, devX, devY, null);
        } finally {
            target.setTransform(savedTransform);
            target.setComposite(savedComposite);
        }
    }

    private Rectangle2D computeFilterRegion(RenderState state, Rectangle2D objectBounds) {
        if (filterObjectBoundingBox) {
            float fx = x.resolveObjectBox((float) objectBounds.getX(), (float) objectBounds.getWidth());
            float fy = y.resolveObjectBox((float) objectBounds.getY(), (float) objectBounds.getHeight());
            float fw = width.resolveObjectSpan((float) objectBounds.getWidth());
            float fh = height.resolveObjectSpan((float) objectBounds.getHeight());
            return new Rectangle2D.Double(fx, fy, fw, fh);
        }
        float vw = state.viewWidth();
        float vh = state.viewHeight();
        return new Rectangle2D.Double(
                x.resolve(vw, vh, Length.Axis.WIDTH),
                y.resolve(vw, vh, Length.Axis.HEIGHT),
                width.resolve(vw, vh, Length.Axis.WIDTH),
                height.resolve(vw, vh, Length.Axis.HEIGHT));
    }

    private static void applyBlur(
            int[] pixels, int width, int height, double sigmaX, double sigmaY, EdgeMode edgeMode) {
        int dX = sigmaX > 0.0 ? kernelDiameter(sigmaX) : 0;
        int dY = sigmaY > 0.0 ? kernelDiameter(sigmaY) : 0;
        int padX = dX > 0 ? Math.max(1, dX) : 0;
        int padY = dY > 0 ? Math.max(1, dY) : 0;
        int paddedW = width + 2 * padX;
        int paddedH = height + 2 * padY;

        int[] padded = createPaddedBuffer(pixels, width, height, padX, padY, paddedW, paddedH, edgeMode);

        if (sigmaX > 0.0) {
            if (sigmaX < BOX_BLUR_THRESHOLD) {
                float[] kernel = computeGaussianKernel(dX, sigmaX);
                padded = convolveHorizontal(padded, paddedW, paddedH, kernel);
            } else {
                horizontalBoxBlur(padded, paddedW, paddedH, dX);
            }
        }
        if (sigmaY > 0.0) {
            if (sigmaY < BOX_BLUR_THRESHOLD) {
                float[] kernel = computeGaussianKernel(dY, sigmaY);
                padded = convolveVertical(padded, paddedW, paddedH, kernel);
            } else {
                verticalBoxBlur(padded, paddedW, paddedH, dY);
            }
        }

        for (int row = 0; row < height; row++) {
            System.arraycopy(padded, (row + padY) * paddedW + padX, pixels, row * width, width);
        }
    }

    private static int[] createPaddedBuffer(
            int[] src, int width, int height, int padX, int padY, int paddedW, int paddedH, EdgeMode edgeMode) {
        int[] padded = new int[paddedW * paddedH];
        for (int row = 0; row < height; row++) {
            System.arraycopy(src, row * width, padded, (row + padY) * paddedW + padX, width);
        }
        if (edgeMode == EdgeMode.NONE || (padX == 0 && padY == 0)) {
            return padded;
        }
        for (int row = 0; row < paddedH; row++) {
            int srcRow = mapCoord(row - padY, height, edgeMode);
            int dstRowStart = row * paddedW;
            int srcRowStart = srcRow * width;
            if (row < padY || row >= padY + height) {
                for (int col = 0; col < paddedW; col++) {
                    int srcCol = mapCoord(col - padX, width, edgeMode);
                    padded[dstRowStart + col] = src[srcRowStart + srcCol];
                }
            } else {
                for (int col = 0; col < padX; col++) {
                    padded[dstRowStart + col] = src[srcRowStart + mapCoord(col - padX, width, edgeMode)];
                }
                for (int col = padX + width; col < paddedW; col++) {
                    padded[dstRowStart + col] = src[srcRowStart + mapCoord(col - padX, width, edgeMode)];
                }
            }
        }
        return padded;
    }

    private static int mapCoord(int index, int size, EdgeMode edgeMode) {
        if (edgeMode == EdgeMode.WRAP) {
            int mod = index % size;
            return mod < 0 ? mod + size : mod;
        }
        return Math.max(0, Math.min(size - 1, index));
    }

    private static void horizontalBoxBlur(int[] buffer, int width, int height, int d) {
        if ((d & 1) == 0) {
            horizontalBoxPass(buffer, width, height, d, d / 2);
            horizontalBoxPass(buffer, width, height, d, d / 2 - 1);
            horizontalBoxPass(buffer, width, height, d + 1, d / 2);
        } else {
            int center = d / 2;
            horizontalBoxPass(buffer, width, height, d, center);
            horizontalBoxPass(buffer, width, height, d, center);
            horizontalBoxPass(buffer, width, height, d, center);
        }
    }

    private static void verticalBoxBlur(int[] buffer, int width, int height, int d) {
        if ((d & 1) == 0) {
            verticalBoxPass(buffer, width, height, d, d / 2);
            verticalBoxPass(buffer, width, height, d, d / 2 - 1);
            verticalBoxPass(buffer, width, height, d + 1, d / 2);
        } else {
            int center = d / 2;
            verticalBoxPass(buffer, width, height, d, center);
            verticalBoxPass(buffer, width, height, d, center);
            verticalBoxPass(buffer, width, height, d, center);
        }
    }

    // 源自 JSVG InplaceBoxBlurFilter 的原地滑动窗口定点数均值模糊
    private static void horizontalBoxPass(int[] data, int width, int height, int boxWidth, int center) {
        if (width < boxWidth) {
            return;
        }
        int[] window = new int[boxWidth];
        int norm = (1 << 24) / boxWidth;
        for (int row = 0; row < height; row++) {
            int rowStart = row * width;
            int end = rowStart + width;
            int read = rowStart;
            int write = rowStart + center;

            int sumA = 0;
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            for (int i = 0; i < boxWidth; i++) {
                int px = data[read++];
                window[i] = px;
                sumA += px >>> 24;
                sumR += (px >>> 16) & 0xFF;
                sumG += (px >>> 8) & 0xFF;
                sumB += px & 0xFF;
            }
            int prevOut = packAverage(sumA, sumR, sumG, sumB, norm);
            data[write++] = prevOut;

            int ring = 0;
            while (read < end) {
                int oldPx = window[ring];
                int newPx = data[read++];
                if (oldPx == newPx) {
                    data[write++] = prevOut;
                } else {
                    sumA += (newPx >>> 24) - (oldPx >>> 24);
                    sumR += ((newPx >>> 16) & 0xFF) - ((oldPx >>> 16) & 0xFF);
                    sumG += ((newPx >>> 8) & 0xFF) - ((oldPx >>> 8) & 0xFF);
                    sumB += (newPx & 0xFF) - (oldPx & 0xFF);
                    window[ring] = newPx;
                    prevOut = packAverage(sumA, sumR, sumG, sumB, norm);
                    data[write++] = prevOut;
                }
                ring++;
                if (ring == boxWidth) {
                    ring = 0;
                }
            }
        }
    }

    private static void verticalBoxPass(int[] data, int width, int height, int boxHeight, int center) {
        if (height < boxHeight) {
            return;
        }
        int[] window = new int[boxHeight];
        int norm = (1 << 24) / boxHeight;
        for (int col = 0; col < width; col++) {
            int end = col + height * width;
            int read = col;
            int write = col + center * width;

            int sumA = 0;
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            for (int i = 0; i < boxHeight; i++) {
                int px = data[read];
                read += width;
                window[i] = px;
                sumA += px >>> 24;
                sumR += (px >>> 16) & 0xFF;
                sumG += (px >>> 8) & 0xFF;
                sumB += px & 0xFF;
            }
            int prevOut = packAverage(sumA, sumR, sumG, sumB, norm);
            data[write] = prevOut;
            write += width;

            int ring = 0;
            while (read < end) {
                int oldPx = window[ring];
                int newPx = data[read];
                read += width;
                if (oldPx == newPx) {
                    data[write] = prevOut;
                } else {
                    sumA += (newPx >>> 24) - (oldPx >>> 24);
                    sumR += ((newPx >>> 16) & 0xFF) - ((oldPx >>> 16) & 0xFF);
                    sumG += ((newPx >>> 8) & 0xFF) - ((oldPx >>> 8) & 0xFF);
                    sumB += (newPx & 0xFF) - (oldPx & 0xFF);
                    window[ring] = newPx;
                    prevOut = packAverage(sumA, sumR, sumG, sumB, norm);
                    data[write] = prevOut;
                }
                write += width;
                ring++;
                if (ring == boxHeight) {
                    ring = 0;
                }
            }
        }
    }

    private static int packAverage(int sumA, int sumR, int sumG, int sumB, int norm) {
        return ((sumA * norm) & 0xFF000000)
                | (((sumR * norm) & 0xFF000000) >>> 8)
                | (((sumG * norm) & 0xFF000000) >>> 16)
                | (((sumB * norm) & 0xFF000000) >>> 24);
    }

    private static int[] convolveHorizontal(int[] src, int width, int height, float[] kernel) {
        int[] dst = new int[src.length];
        int half = kernel.length / 2;
        for (int row = 0; row < height; row++) {
            int rowStart = row * width;
            for (int col = 0; col < width; col++) {
                float a = 0.0F;
                float r = 0.0F;
                float g = 0.0F;
                float b = 0.0F;
                for (int k = 0; k < kernel.length; k++) {
                    int sampleCol = Math.max(0, Math.min(width - 1, col + k - half));
                    int px = src[rowStart + sampleCol];
                    float w = kernel[k];
                    a += (px >>> 24) * w;
                    r += ((px >>> 16) & 0xFF) * w;
                    g += ((px >>> 8) & 0xFF) * w;
                    b += (px & 0xFF) * w;
                }
                dst[rowStart + col] = packClamped(a, r, g, b);
            }
        }
        return dst;
    }

    private static int[] convolveVertical(int[] src, int width, int height, float[] kernel) {
        int[] dst = new int[src.length];
        int half = kernel.length / 2;
        for (int row = 0; row < height; row++) {
            int rowStart = row * width;
            for (int col = 0; col < width; col++) {
                float a = 0.0F;
                float r = 0.0F;
                float g = 0.0F;
                float b = 0.0F;
                for (int k = 0; k < kernel.length; k++) {
                    int sampleRow = Math.max(0, Math.min(height - 1, row + k - half));
                    int px = src[sampleRow * width + col];
                    float w = kernel[k];
                    a += (px >>> 24) * w;
                    r += ((px >>> 16) & 0xFF) * w;
                    g += ((px >>> 8) & 0xFF) * w;
                    b += (px & 0xFF) * w;
                }
                dst[rowStart + col] = packClamped(a, r, g, b);
            }
        }
        return dst;
    }

    private static int packClamped(float a, float r, float g, float b) {
        int ia = Math.max(0, Math.min(255, Math.round(a)));
        int ir = Math.max(0, Math.min(ia, Math.round(r)));
        int ig = Math.max(0, Math.min(ia, Math.round(g)));
        int ib = Math.max(0, Math.min(ia, Math.round(b)));
        return (ia << 24) | (ir << 16) | (ig << 8) | ib;
    }

    private static int kernelDiameter(double sigma) {
        if (sigma < BOX_BLUR_THRESHOLD) {
            float area = (float) (0.5 / (sigma * SQRT_2_PI));
            int radius = 0;
            while (area < 0.499F) {
                area += normalConvolve(radius, sigma);
                radius++;
            }
            return radius * 2 + 1;
        }
        return (int) Math.floor(THREE_QUARTER_SQRT_2_PI * sigma + 0.5);
    }

    private static float[] computeGaussianKernel(int diameter, double sigma) {
        float[] data = new float[diameter];
        int half = diameter / 2;
        float sum = 0.0F;
        for (int i = 0; i < diameter; i++) {
            data[i] = normalConvolve(i - half, sigma);
            sum += data[i];
        }
        if (sum > 0.0F) {
            for (int i = 0; i < diameter; i++) {
                data[i] /= sum;
            }
        }
        return data;
    }

    private static float normalConvolve(float x, double sigma) {
        return (float) (Math.exp(-(x * x) / (2.0 * sigma * sigma)) / (sigma * SQRT_2_PI));
    }

    private static boolean isCompletelyTransparent(int[] pixels) {
        for (int px : pixels) {
            if (px != 0) {
                return false;
            }
        }
        return true;
    }

    static Rectangle2D transformBounds(AffineTransform transform, Rectangle2D rect) {
        if (transform.isIdentity()) {
            return rect.getBounds2D();
        }
        double[] xs = {rect.getMinX(), rect.getMaxX(), rect.getMinX(), rect.getMaxX()};
        double[] ys = {rect.getMinY(), rect.getMinY(), rect.getMaxY(), rect.getMaxY()};
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        Point2D.Double pt = new Point2D.Double();
        for (int i = 0; i < 4; i++) {
            pt.setLocation(xs[i], ys[i]);
            transform.transform(pt, pt);
            if (pt.x < minX) minX = pt.x;
            if (pt.y < minY) minY = pt.y;
            if (pt.x > maxX) maxX = pt.x;
            if (pt.y > maxY) maxY = pt.y;
        }
        return new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY);
    }

    static Composite deriveOpacity(Composite current, float opacity) {
        float clamped = Math.max(0.0F, Math.min(1.0F, opacity));
        if (current instanceof AlphaComposite alpha) {
            return alpha.derive(Math.max(0.0F, Math.min(1.0F, alpha.getAlpha() * clamped)));
        }
        return AlphaComposite.getInstance(AlphaComposite.SRC_OVER, clamped);
    }
}
