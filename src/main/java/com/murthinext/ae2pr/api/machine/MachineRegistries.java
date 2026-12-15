package com.murthinext.ae2pr.api.machine;

import com.murthinext.ae2pr.api.Ids;
import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

// 机器模板使用的延迟注册表，由模组侧在构造时注入
public final class MachineRegistries {

    private static DeferredRegister<Block> blocks;
    private static DeferredRegister<Item> items;
    private static DeferredRegister<BlockEntityType<?>> blockEntities;
    private static DeferredRegister<MenuType<?>> menus;
    private static DeferredRegister<RecipeType<?>> recipeTypes;
    private static DeferredRegister<RecipeSerializer<?>> recipeSerializers;

    private static boolean installed;

    private MachineRegistries() {}

    public static synchronized void install(
            DeferredRegister<Block> blocks,
            DeferredRegister<Item> items,
            DeferredRegister<BlockEntityType<?>> blockEntities,
            DeferredRegister<MenuType<?>> menus,
            DeferredRegister<RecipeType<?>> recipeTypes,
            DeferredRegister<RecipeSerializer<?>> recipeSerializers) {
        if (installed) {
            throw new IllegalStateException("Machine registries already installed");
        }
        installed = true;
        MachineRegistries.blocks = blocks;
        MachineRegistries.items = items;
        MachineRegistries.blockEntities = blockEntities;
        MachineRegistries.menus = menus;
        MachineRegistries.recipeTypes = recipeTypes;
        MachineRegistries.recipeSerializers = recipeSerializers;
    }

    @SuppressWarnings("unchecked")
    public static <R extends Recipe<?>> RegistryObject<RecipeType<R>> registerRecipeType(String id) {
        DeferredRegister<RecipeType<?>> registry = require(recipeTypes, "recipeTypes");
        return (RegistryObject<RecipeType<R>>) (RegistryObject<?>)
                registry.register(id, (Supplier<RecipeType<?>>) (Supplier<?>) () -> RecipeType.simple(Ids.of(id)));
    }

    @SuppressWarnings("unchecked")
    public static <R extends Recipe<?>> RegistryObject<RecipeSerializer<R>> registerRecipeSerializer(
            String id, Supplier<RecipeSerializer<R>> factory) {
        DeferredRegister<RecipeSerializer<?>> registry = require(recipeSerializers, "recipeSerializers");
        return (RegistryObject<RecipeSerializer<R>>)
                (RegistryObject<?>) registry.register(id, (Supplier<RecipeSerializer<?>>) (Supplier<?>) factory);
    }

    static DeferredRegister<Block> blocks() {
        return require(blocks, "blocks");
    }

    static DeferredRegister<Item> items() {
        return require(items, "items");
    }

    static DeferredRegister<BlockEntityType<?>> blockEntities() {
        return require(blockEntities, "blockEntities");
    }

    static DeferredRegister<MenuType<?>> menus() {
        return require(menus, "menus");
    }

    private static <T> T require(T registry, String name) {
        if (registry == null) {
            throw new IllegalStateException("Machine registries not installed: " + name);
        }
        return registry;
    }
}
