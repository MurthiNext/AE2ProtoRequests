package com.murthinext.ae2pr.api.def;

import com.murthinext.ae2pr.api.wrench.Wrenchable;
import net.minecraft.world.level.block.GlassBlock;

class DisassemblableGlassBlock extends GlassBlock implements Wrenchable {

    DisassemblableGlassBlock(Properties properties) {
        super(properties);
    }
}
