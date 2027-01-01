package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import java.util.Map;

final class TerminalIconAtlasData {

    record UvRect(float u0, float v0, float u1, float v1) {}

    record SdfAtlas(int width, int height, int[] pixels, Map<TerminalSvg, UvRect> regions) {}

    record DocumentAtlas(int width, int height, int[] pixels, Map<TerminalSvg, UvRect> regions) {}

    record TitleAtlas(
            int width,
            int height,
            int[] pixels,
            float docWidth,
            float docHeight,
            long animationEndMillis,
            UvRect[] frames) {}

    record Bundle(SdfAtlas sdf, DocumentAtlas documents, TitleAtlas title) {}
}
