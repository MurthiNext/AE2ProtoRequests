package com.murthinext.ae2pr.api.def;

import com.murthinext.ae2pr.api.util.OrderedRegistry;
import java.util.List;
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
    private final OrderedRegistry<BlockSet<?>> entries = new OrderedRegistry<>("block", BlockSet::id);

    public BlockRegistry(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        this.blocks = blocks;
        this.items = items;
    }

    public BlockBuilder<Block> define(String id) {
        return new BlockBuilder<>(this, id);
    }

    public List<BlockSet<?>> all() {
        return entries.all();
    }

    public List<BlockSet<?>> group(BlockGroup group) {
        return entries.all().stream().filter(set -> set.group() == group).toList();
    }

    @Nullable
    public BlockSet<?> byId(String id) {
        return entries.byId(id);
    }

    <T extends Block> BlockSet<T> add(BlockSet<T> set) {
        entries.add(set);
        return set;
    }

    DeferredRegister<Block> blocks() {
        return blocks;
    }

    DeferredRegister<Item> items() {
        return items;
    }
}
