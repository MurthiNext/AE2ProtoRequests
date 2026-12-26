package com.murthinext.ae2pr.api.client.ctm;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
final class CTMGeometry {

    static final int STRIDE = 8;
    static final int UV_OFFSET = 4;

    private CTMGeometry() {}

    static int sectionCount(TextureAtlasSprite atlas) {
        int width = atlas.contents().width();
        int height = atlas.contents().height();
        return width > 0 && height % width == 0 ? height / width : 1;
    }

    // 边掩码：bit0 = 最小 U 侧、bit1 = 最大 U 侧、bit2 = 最小 V 侧、bit3 = 最大 V 侧
    static int edgeMask(@Nullable Direction uAxis, @Nullable Direction vAxis, int worldMask) {
        int mask = 0;
        if (uAxis != null) {
            if (CTMMask.connected(worldMask, uAxis.getOpposite())) {
                mask |= 1;
            }
            if (CTMMask.connected(worldMask, uAxis)) {
                mask |= 2;
            }
        }
        if (vAxis != null) {
            if (CTMMask.connected(worldMask, vAxis.getOpposite())) {
                mask |= 4;
            }
            if (CTMMask.connected(worldMask, vAxis)) {
                mask |= 8;
            }
        }
        return mask;
    }

    static boolean diagonalConnected(
            int cornerBit, int edgeMask, int worldMask, @Nullable Direction uAxis, @Nullable Direction vAxis) {
        if (uAxis == null || vAxis == null) {
            return false;
        }
        Direction minU = uAxis.getOpposite();
        Direction minV = vAxis.getOpposite();
        return switch (cornerBit) {
            case 1 -> (edgeMask & 0b0101) == 0b0101 && CTMMask.connected(worldMask, minU, minV);
            case 2 -> (edgeMask & 0b0110) == 0b0110 && CTMMask.connected(worldMask, uAxis, minV);
            case 4 -> (edgeMask & 0b1001) == 0b1001 && CTMMask.connected(worldMask, minU, vAxis);
            default -> (edgeMask & 0b1010) == 0b1010 && CTMMask.connected(worldMask, uAxis, vAxis);
        };
    }
}
