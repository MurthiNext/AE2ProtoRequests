package com.murthinext.ae2pr.api.client.ctm;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 连接纹理的图集布局类型，决定基础贴图对应的连接方式与图集每边格数。
 */
@OnlyIn(Dist.CLIENT)
enum CTMLayout {

    /** 仅登记底图用于换装取图，不参与连接。 */
    SPRITE_ONLY(0),

    /** 8×8 47-tile 图集，整面按边角状态选单块，见 {@link Tile47CTMMeshBuilder}。 */
    TILE_47(8),

    /** 4×4 象限图集，整面拆为四个象限分别取块，见 {@link QuadrantCTMMeshBuilder}。 */
    QUADRANT(4);

    private final int grid;

    CTMLayout(int grid) {
        this.grid = grid;
    }

    /**
     * 图集每边的格数；仅登记底图的布局为 0。
     */
    int grid() {
        return grid;
    }

    boolean connected() {
        return this != SPRITE_ONLY;
    }
}
