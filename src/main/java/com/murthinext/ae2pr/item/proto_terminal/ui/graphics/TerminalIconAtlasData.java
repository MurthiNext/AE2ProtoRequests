package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import java.util.Map;

final class TerminalIconAtlasData {

    record UvRect(float u0, float v0, float u1, float v1) {}

    record ImageData(int width, int height, int[] pixels) {}

    record Metadata(
            Map<TerminalSvg, UvRect> sdfRegions,
            Map<TerminalSvg, UvRect> documentRegions,
            float titleDocWidth,
            float titleDocHeight,
            long titleAnimationEndMillis,
            UvRect[] titleFrames) {}

    record UploadBundle(Metadata metadata, ImageData sdf, ImageData documents, ImageData title) {}
}
