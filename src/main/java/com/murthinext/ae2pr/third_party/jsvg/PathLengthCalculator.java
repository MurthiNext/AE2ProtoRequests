package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Shape;
import java.awt.geom.PathIterator;

final class PathLengthCalculator {

    // 12 点高斯-勒让德求积节点与权重（源自 JSVG PathLengthCalculator）
    private static final double[] GAUSS_ABSCISSAE = {
        -0.9815606342467192,
        -0.9041172563704749,
        -0.7699026741943047,
        -0.5873179542866175,
        -0.3678314989981802,
        -0.1252334085114689,
        0.1252334085114689,
        0.3678314989981802,
        0.5873179542866175,
        0.7699026741943047,
        0.9041172563704749,
        0.9815606342467192
    };

    private static final double[] GAUSS_WEIGHTS = {
        0.0471753363865118,
        0.1069393259953184,
        0.1600783285433462,
        0.2031674267230659,
        0.2334925365383548,
        0.2491470458134028,
        0.2491470458134028,
        0.2334925365383548,
        0.2031674267230659,
        0.1600783285433462,
        0.1069393259953184,
        0.0471753363865118
    };

    private double x;
    private double y;
    private double xStart;
    private double yStart;

    static double pathLength(Shape shape) {
        PathIterator iterator = shape.getPathIterator(null);
        PathLengthCalculator calculator = new PathLengthCalculator();
        double total = 0.0;
        double[] coords = new double[6];
        while (!iterator.isDone()) {
            total += calculator.segmentLength(iterator.currentSegment(coords), coords);
            iterator.next();
        }
        return total;
    }

    private double segmentLength(int type, double[] coords) {
        switch (type) {
            case PathIterator.SEG_MOVETO -> {
                x = coords[0];
                y = coords[1];
                xStart = x;
                yStart = y;
                return 0.0;
            }
            case PathIterator.SEG_LINETO -> {
                double length = lineLength(x, y, coords[0], coords[1]);
                x = coords[0];
                y = coords[1];
                return length;
            }
            case PathIterator.SEG_QUADTO -> {
                double length = quadraticLength(x, y, coords[0], coords[1], coords[2], coords[3]);
                x = coords[2];
                y = coords[3];
                return length;
            }
            case PathIterator.SEG_CUBICTO -> {
                double length = cubicLength(x, y, coords[0], coords[1], coords[2], coords[3], coords[4], coords[5]);
                x = coords[4];
                y = coords[5];
                return length;
            }
            case PathIterator.SEG_CLOSE -> {
                double length = lineLength(x, y, xStart, yStart);
                x = xStart;
                y = yStart;
                return length;
            }
            default -> throw new IllegalStateException("Unknown path segment type: " + type);
        }
    }

    private static double lineLength(double x0, double y0, double x1, double y1) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static double quadraticLength(double x0, double y0, double x1, double y1, double x2, double y2) {
        if (x0 == x2 && y0 == y2) {
            return (x0 == x1 && y0 == y1) ? 0.0 : lineLength(x0, y0, x1, y1);
        }
        if ((x0 == x1 && y0 == y1) || (x2 == x1 && y2 == y1)) {
            return lineLength(x0, y0, x2, y2);
        }
        double ax = x1 - x0;
        double ay = y1 - y0;
        double bx = x0 - 2.0 * x1 + x2;
        double by = y0 - 2.0 * y1 + y2;
        if (bx == 0.0 && by == 0.0) {
            return 2.0 * lineLength(0.0, 0.0, ax, ay);
        }
        double a = 4.0 * (bx * bx + by * by);
        double b = 8.0 * (ax * bx + ay * by);
        double c = 4.0 * (ax * ax + ay * ay);
        double disc = 4.0 * c * a - b * b;
        double twoAPlusB = 2.0 * a + b;
        double abc = a + b + c;
        double term1 = (0.25 / a) * (twoAPlusB * Math.sqrt(abc) - b * Math.sqrt(c));
        if (disc == 0.0) {
            return term1;
        }
        double term2 = (disc / (8.0 * Math.pow(a, 1.5)))
                * (Math.log(2.0 * Math.sqrt(a * abc) + twoAPlusB) - Math.log(2.0 * Math.sqrt(a * c) + b));
        return term1 + term2;
    }

    private static double cubicLength(
            double x0, double y0, double x1, double y1, double x2, double y2, double x3, double y3) {
        double dx0 = x1 - x0;
        double dy0 = y1 - y0;
        double dx1 = x2 - x1;
        double dy1 = y2 - y1;
        double dx2 = x3 - x2;
        double dy2 = y3 - y2;
        double sum = 0.0;
        for (int i = 0; i < GAUSS_ABSCISSAE.length; i++) {
            double t = (GAUSS_ABSCISSAE[i] + 1.0) * 0.5;
            double u = 1.0 - t;
            double dxt = dx0 * u * u + 2.0 * dx1 * u * t + dx2 * t * t;
            double dyt = dy0 * u * u + 2.0 * dy1 * u * t + dy2 * t * t;
            sum += GAUSS_WEIGHTS[i] * Math.sqrt(dxt * dxt + dyt * dyt);
        }
        return 1.5 * sum;
    }
}
