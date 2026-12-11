package com.murthinext.ae2pr.api.def;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final List<FluidSet> all = new ArrayList<>();
    private final Map<String, FluidSet> byId = new LinkedHashMap<>();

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
        return List.copyOf(all);
    }

    @Nullable
    public FluidSet byId(String id) {
        return byId.get(id);
    }

    FluidSet add(FluidSet set) {
        if (byId.putIfAbsent(set.id(), set) != null) {
            throw new IllegalStateException("Duplicate fluid id: " + set.id());
        }
        all.add(set);
        return set;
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
