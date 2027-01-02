package com.murthinext.ae2pr.api.mining;

import java.util.List;
import net.minecraft.server.level.ServerLevel;

@FunctionalInterface
public interface OrePoolSource {

    List<MiningPoolEntry> scan(ServerLevel level);
}
