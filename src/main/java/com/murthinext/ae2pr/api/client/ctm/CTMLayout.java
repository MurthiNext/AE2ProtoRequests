package com.murthinext.ae2pr.api.client.ctm;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 连接纹理的图集布局：grid 为图集每边格数
@OnlyIn(Dist.CLIENT)
enum CTMLayout {
    // 仅登记底图，不参与连接
    SPRITE_ONLY(0),
    TILE_47(8),
    QUADRANT(4);

    private final int grid;

    CTMLayout(int grid) {
        this.grid = grid;
    }

    int grid() {
        return grid;
    }

    boolean connected() {
        return this != SPRITE_ONLY;
    }
}
