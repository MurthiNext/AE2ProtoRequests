package com.murthinext.ae2pr.api.def.type;

import com.murthinext.ae2pr.api.wrench.Wrenchable;
import net.minecraft.world.level.block.GlassBlock;

public class DisassemblableGlassBlock extends GlassBlock implements Wrenchable {

    public DisassemblableGlassBlock(Properties properties) {
        super(properties);
    }
}
