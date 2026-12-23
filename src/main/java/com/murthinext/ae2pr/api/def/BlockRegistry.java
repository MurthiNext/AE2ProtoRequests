package com.murthinext.ae2pr.api.def;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * 方块注册上下文：绑定方块与物品注册表，并维护声明顺序。
 */
public final class BlockRegistry {

    private final DeferredRegister<Block> blocks;
    private final DeferredRegister<Item> items;
    private final List<BlockSet<?>> all = new ArrayList<>();
    private final Map<String, BlockSet<?>> byId = new LinkedHashMap<>();

    public BlockRegistry(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        this.blocks = blocks;
        this.items = items;
    }

    public BlockBuilder<Block> define(String id) {
        return new BlockBuilder<>(this, id);
    }

    public List<BlockSet<?>> all() {
        return List.copyOf(all);
    }

    public List<BlockSet<?>> group(BlockGroup group) {
        return all.stream().filter(set -> set.group() == group).toList();
    }

    @Nullable
    public BlockSet<?> byId(String id) {
        return byId.get(id);
    }

    <T extends Block> BlockSet<T> add(BlockSet<T> set) {
        if (byId.putIfAbsent(set.id(), set) != null) {
            throw new IllegalStateException("Duplicate block id: " + set.id());
        }
        all.add(set);
        return set;
    }

    DeferredRegister<Block> blocks() {
        return blocks;
    }

    DeferredRegister<Item> items() {
        return items;
    }
}
