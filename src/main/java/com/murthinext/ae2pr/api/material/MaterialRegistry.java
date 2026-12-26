package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.def.FluidRegistry;
import com.murthinext.ae2pr.api.util.OrderedRegistry;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * 材料注册上下文：绑定物品与流体注册表，并维护声明顺序。
 */
public final class MaterialRegistry {

    private final DeferredRegister<Item> items;
    private final FluidRegistry fluids;
    private final OrderedRegistry<Material> entries = new OrderedRegistry<>("material", Material::id);

    public MaterialRegistry(DeferredRegister<Item> items, FluidRegistry fluids) {
        this.items = items;
        this.fluids = fluids;
    }

    public MaterialBuilder define(String id) {
        return new MaterialBuilder(this, id);
    }

    public List<Material> all() {
        return entries.all();
    }

    @Nullable
    public Material byId(String id) {
        return entries.byId(id);
    }

    Material add(Material material) {
        return entries.add(material);
    }

    DeferredRegister<Item> items() {
        return items;
    }

    FluidRegistry fluids() {
        return fluids;
    }
}
