package com.murthinext.ae2pr.api.multiblock.module;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

public record ModuleInstance(BlockPos pos, Block block, ModuleDefinition definition) {}
