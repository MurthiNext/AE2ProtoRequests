package com.murthinext.ae2pr.api.mining;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

@FunctionalInterface
public interface OreEntryFilter {

    Predicate<MiningPoolEntry> filterAt(ServerLevel level, BlockPos pos);
}
