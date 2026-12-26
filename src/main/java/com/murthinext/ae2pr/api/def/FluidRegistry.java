package com.murthinext.ae2pr.api.def;

import com.murthinext.ae2pr.api.util.OrderedRegistry;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * 流体注册上下文：绑定流体类型、流体、物品与方块注册表，并维护声明顺序。
 */
public final class FluidRegistry {

    private final DeferredRegister<FluidType> types;
    private final DeferredRegister<Fluid> fluids;
    private final DeferredRegister<Item> items;
    private final BlockRegistry blocks;
    private final OrderedRegistry<FluidSet> entries = new OrderedRegistry<>("fluid", FluidSet::id);

    public FluidRegistry(
            DeferredRegister<FluidType> types,
            DeferredRegister<Fluid> fluids,
            DeferredRegister<Item> items,
            BlockRegistry blocks) {
        this.types = types;
        this.fluids = fluids;
        this.items = items;
        this.blocks = blocks;
    }

    public FluidBuilder define(String id) {
        return new FluidBuilder(this, id);
    }

    public List<FluidSet> all() {
        return entries.all();
    }

    @Nullable
    public FluidSet byId(String id) {
        return entries.byId(id);
    }

    FluidSet add(FluidSet set) {
        return entries.add(set);
    }

    DeferredRegister<FluidType> types() {
        return types;
    }

    DeferredRegister<Fluid> fluids() {
        return fluids;
    }

    DeferredRegister<Item> items() {
        return items;
    }

    BlockRegistry blocks() {
        return blocks;
    }
}
