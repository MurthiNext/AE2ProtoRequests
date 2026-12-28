package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;

final class PathParser {

    private PathParser() {}

    static Path2D.Float parse(String data, int windingRule) {
        Path2D.Float path = new Path2D.Float(windingRule);
        if (data == null || data.isBlank()) {
            return path;
        }
        NumberParser.Scanner scanner = new NumberParser.Scanner(data);
        float curX = 0.0F;
        float curY = 0.0F;
        float startX = 0.0F;
        float startY = 0.0F;
        float lastCtrlX = 0.0F;
        float lastCtrlY = 0.0F;
        char prevCmd = 0;
        char cmd = 0;

        while (scanner.hasNext()) {
            char peek = scanner.peek();
            if (isCommand(peek)) {
                cmd = scanner.consumeChar();
            } else if (cmd == 0) {
                break;
            }

            boolean relative = Character.isLowerCase(cmd);
            char upper = Character.toUpperCase(cmd);

            switch (upper) {
                case 'M' -> {
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(x) || Float.isNaN(y)) {
                        return path;
                    }
                    if (relative) {
                        x += curX;
                        y += curY;
                    }
                    path.moveTo(x, y);
                    curX = x;
                    curY = y;
                    startX = x;
                    startY = y;
                    lastCtrlX = x;
                    lastCtrlY = y;
                    prevCmd = cmd;
                    // SVG 规范：M/m 后的隐式重复坐标视为 L/l
                    cmd = relative ? 'l' : 'L';
                }
                case 'L' -> {
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(x) || Float.isNaN(y)) {
                        return path;
                    }
                    if (relative) {
                        x += curX;
                        y += curY;
                    }
                    path.lineTo(x, y);
                    curX = x;
                    curY = y;
                    lastCtrlX = x;
                    lastCtrlY = y;
                    prevCmd = cmd;
                }
                case 'H' -> {
                    float x = scanner.nextFloat();
                    if (Float.isNaN(x)) {
                        return path;
                    }
                    if (relative) {
                        x += curX;
                    }
                    path.lineTo(x, curY);
                    curX = x;
                    lastCtrlX = curX;
                    lastCtrlY = curY;
                    prevCmd = cmd;
                }
                case 'V' -> {
                    float y = scanner.nextFloat();
                    if (Float.isNaN(y)) {
                        return path;
                    }
                    if (relative) {
                        y += curY;
                    }
                    path.lineTo(curX, y);
                    curY = y;
                    lastCtrlX = curX;
                    lastCtrlY = curY;
                    prevCmd = cmd;
                }
                case 'C' -> {
                    float x1 = scanner.nextFloat();
                    float y1 = scanner.nextFloat();
                    float x2 = scanner.nextFloat();
                    float y2 = scanner.nextFloat();
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(y)) {
                        return path;
                    }
                    if (relative) {
                        x1 += curX;
                        y1 += curY;
                        x2 += curX;
                        y2 += curY;
                        x += curX;
                        y += curY;
                    }
                    path.curveTo(x1, y1, x2, y2, x, y);
                    lastCtrlX = x2;
                    lastCtrlY = y2;
                    curX = x;
                    curY = y;
                    prevCmd = cmd;
                }
                case 'S' -> {
                    float x2 = scanner.nextFloat();
                    float y2 = scanner.nextFloat();
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(y)) {
                        return path;
                    }
                    float x1 = isCubic(prevCmd) ? 2.0F * curX - lastCtrlX : curX;
                    float y1 = isCubic(prevCmd) ? 2.0F * curY - lastCtrlY : curY;
                    if (relative) {
                        x2 += curX;
                        y2 += curY;
                        x += curX;
                        y += curY;
                    }
                    path.curveTo(x1, y1, x2, y2, x, y);
                    lastCtrlX = x2;
                    lastCtrlY = y2;
                    curX = x;
                    curY = y;
                    prevCmd = cmd;
                }
                case 'Q' -> {
                    float x1 = scanner.nextFloat();
                    float y1 = scanner.nextFloat();
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(y)) {
                        return path;
                    }
                    if (relative) {
                        x1 += curX;
                        y1 += curY;
                        x += curX;
                        y += curY;
                    }
                    path.quadTo(x1, y1, x, y);
                    lastCtrlX = x1;
                    lastCtrlY = y1;
                    curX = x;
                    curY = y;
                    prevCmd = cmd;
                }
                case 'T' -> {
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(y)) {
                        return path;
                    }
                    float x1 = isQuad(prevCmd) ? 2.0F * curX - lastCtrlX : curX;
                    float y1 = isQuad(prevCmd) ? 2.0F * curY - lastCtrlY : curY;
                    if (relative) {
                        x += curX;
                        y += curY;
                    }
                    path.quadTo(x1, y1, x, y);
                    lastCtrlX = x1;
                    lastCtrlY = y1;
                    curX = x;
                    curY = y;
                    prevCmd = cmd;
                }
                case 'A' -> {
                    float rx = scanner.nextFloat();
                    float ry = scanner.nextFloat();
                    float xAxisRot = scanner.nextFloat();
                    boolean largeArc = scanner.nextFlag();
                    boolean sweep = scanner.nextFlag();
                    float x = scanner.nextFloat();
                    float y = scanner.nextFloat();
                    if (Float.isNaN(y)) {
                        return path;
                    }
                    if (relative) {
                        x += curX;
                        y += curY;
                    }
                    arcTo(path, curX, curY, rx, ry, xAxisRot, largeArc, sweep, x, y);
                    curX = x;
                    curY = y;
                    lastCtrlX = x;
                    lastCtrlY = y;
                    prevCmd = cmd;
                }
                case 'Z' -> {
                    path.closePath();
                    curX = startX;
                    curY = startY;
                    lastCtrlX = startX;
                    lastCtrlY = startY;
                    prevCmd = cmd;
                    cmd = 0;
                }
                default -> {
                    return path;
                }
            }
        }
        return path;
    }

    private static boolean isCommand(char c) {
        return switch (Character.toUpperCase(c)) {
            case 'M', 'L', 'H', 'V', 'C', 'S', 'Q', 'T', 'A', 'Z' -> true;
            default -> false;
        };
    }

    private static boolean isCubic(char c) {
        char u = Character.toUpperCase(c);
        return u == 'C' || u == 'S';
    }

    private static boolean isQuad(char c) {
        char u = Character.toUpperCase(c);
        return u == 'Q' || u == 'T';
    }

    private static void arcTo(
            Path2D path,
            float x0,
            float y0,
            float rx,
            float ry,
            float xAxisRot,
            boolean largeArc,
            boolean sweep,
            float x,
            float y) {
        if (rx == 0.0F || ry == 0.0F) {
            path.lineTo(x, y);
            return;
        }
        if (x0 == x && y0 == y) {
            return;
        }
        Arc2D arc = computeRawArc(x0, y0, rx, ry, xAxisRot, largeArc, sweep, x, y);
        AffineTransform rotate =
                AffineTransform.getRotateInstance(Math.toRadians(xAxisRot), arc.getCenterX(), arc.getCenterY());
        Shape transformed = rotate.createTransformedShape(arc);
        path.append(transformed, true);
    }

    private static Arc2D computeRawArc(
            double x0,
            double y0,
            double rxIn,
            double ryIn,
            double angleDeg,
            boolean largeArc,
            boolean sweep,
            double x,
            double y) {
        double dx2 = (x0 - x) / 2.0;
        double dy2 = (y0 - y) / 2.0;
        double angle = Math.toRadians(angleDeg % 360.0);
        double cosAngle = Math.cos(angle);
        double sinAngle = Math.sin(angle);

        double x1 = cosAngle * dx2 + sinAngle * dy2;
        double y1 = -sinAngle * dx2 + cosAngle * dy2;

        double rx = Math.abs(rxIn);
        double ry = Math.abs(ryIn);
        double prx = rx * rx;
        double pry = ry * ry;
        double px1 = x1 * x1;
        double py1 = y1 * y1;

        double radiiCheck = px1 / prx + py1 / pry;
        if (radiiCheck > 1.0) {
            double scale = Math.sqrt(radiiCheck);
            rx *= scale;
            ry *= scale;
            prx = rx * rx;
            pry = ry * ry;
        }

        double sign = largeArc == sweep ? -1.0 : 1.0;
        double sq = (prx * pry - prx * py1 - pry * px1) / (prx * py1 + pry * px1);
        double coef = sign * Math.sqrt(Math.max(0.0, sq));
        double cx1 = coef * ((rx * y1) / ry);
        double cy1 = coef * -((ry * x1) / rx);

        double sx2 = (x0 + x) / 2.0;
        double sy2 = (y0 + y) / 2.0;
        double cx = sx2 + (cosAngle * cx1 - sinAngle * cy1);
        double cy = sy2 + (sinAngle * cx1 + cosAngle * cy1);

        double ux = (x1 - cx1) / rx;
        double uy = (y1 - cy1) / ry;
        double vx = (-x1 - cx1) / rx;
        double vy = (-y1 - cy1) / ry;

        double n = Math.sqrt(ux * ux + uy * uy);
        double p = ux;
        sign = uy < 0.0 ? -1.0 : 1.0;
        double angleStart = Math.toDegrees(sign * Math.acos(clampUnit(p / n)));

        n = Math.sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy));
        p = ux * vx + uy * vy;
        sign = (ux * vy - uy * vx) < 0.0 ? -1.0 : 1.0;
        double angleExtent = Math.toDegrees(sign * Math.acos(clampUnit(p / n)));
        if (!sweep && angleExtent > 0.0) {
            angleExtent -= 360.0;
        } else if (sweep && angleExtent < 0.0) {
            angleExtent += 360.0;
        }
        angleExtent %= 360.0;
        angleStart %= 360.0;

        Arc2D.Double arc = new Arc2D.Double();
        arc.x = cx - rx;
        arc.y = cy - ry;
        arc.width = rx * 2.0;
        arc.height = ry * 2.0;
        arc.start = -angleStart;
        arc.extent = -angleExtent;
        return arc;
    }

    private static double clampUnit(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }
}
