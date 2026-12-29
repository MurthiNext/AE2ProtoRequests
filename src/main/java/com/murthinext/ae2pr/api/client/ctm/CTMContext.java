package com.murthinext.ae2pr.api.client.ctm;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 单方块网格构建周期内的 CTM 上下文：缓存本地连接掩码与连通域全局状态，避免跨六面重复遍历。
 */
@OnlyIn(Dist.CLIENT)
public final class CTMContext {

    private static final int UNCOMPUTED = -1;

    private final BlockAndTintGetter level;
    private final BlockPos pos;
    private final BlockState state;
    private final IntSupplier maskSupplier;
    private int worldMask = UNCOMPUTED;

    @Nullable
    private Map<Object, Object> globalStates;

    CTMContext(BlockAndTintGetter level, BlockPos pos, BlockState state, IntSupplier maskSupplier) {
        this.level = level;
        this.pos = pos;
        this.state = state;
        this.maskSupplier = maskSupplier;
    }

    public BlockAndTintGetter level() {
        return level;
    }

    public BlockPos pos() {
        return pos;
    }

    public BlockState state() {
        return state;
    }

    public int worldMask() {
        if (worldMask == UNCOMPUTED) {
            worldMask = maskSupplier.getAsInt();
        }
        return worldMask;
    }

    @SuppressWarnings("unchecked")
    public <T> T globalState(Object key, Supplier<T> resolver) {
        if (globalStates == null) {
            globalStates = new IdentityHashMap<>(2);
        }
        if (globalStates.containsKey(key)) {
            return (T) globalStates.get(key);
        }
        T resolved = resolver.get();
        globalStates.put(key, resolved);
        return resolved;
    }
}
