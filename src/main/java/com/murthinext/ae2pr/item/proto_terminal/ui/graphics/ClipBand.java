package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 斜边面板或动态数据流边界的扫描线剪裁带
@OnlyIn(Dist.CLIENT)
public record ClipBand(int left, int top, int right, int bottom) {

    public static List<ClipBand> slantPanel(double x, double y, double width, double height, double slant) {
        if (width <= slant || height <= 0) {
            return List.of();
        }
        List<ClipBand> bands = new ArrayList<>();
        int top = (int) Math.ceil(y - 0.5);
        int bottom = (int) Math.ceil(y + height - 0.5);
        for (int row = top; row < bottom; row++) {
            double edge = x + slant * (1 - (row + 0.5 - y) / height);
            int left = (int) Math.ceil(edge - 0.5);
            int right = (int) Math.ceil(edge + width - slant - 0.5);
            if (right <= left) {
                continue;
            }
            if (!bands.isEmpty()) {
                ClipBand previous = bands.get(bands.size() - 1);
                if (previous.left() == left && previous.right() == right && previous.bottom() == row) {
                    bands.set(bands.size() - 1, new ClipBand(left, previous.top(), right, row + 1));
                    continue;
                }
            }
            bands.add(new ClipBand(left, row, right, row + 1));
        }
        return List.copyOf(bands);
    }
}
