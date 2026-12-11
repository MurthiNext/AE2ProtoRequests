package com.murthinext.ae2pr.api.def.type;

import com.murthinext.ae2pr.api.text.Voltage;
import com.murthinext.ae2pr.api.wrench.Wrenchable;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.Block;

public class DisassemblableBlock extends Block implements Wrenchable {

    public DisassemblableBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MutableComponent getName() {
        return Voltage.name(getDescriptionId());
    }
}
