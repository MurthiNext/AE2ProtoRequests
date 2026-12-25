package com.murthinext.ae2pr.api.machine;

import com.murthinext.ae2pr.api.Ids;
import java.util.Objects;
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
public final class MachineRegistryHook {

    private record Registries(
            DeferredRegister<Block> blocks,
            DeferredRegister<Item> items,
            DeferredRegister<BlockEntityType<?>> blockEntities,
            DeferredRegister<MenuType<?>> menus,
            DeferredRegister<RecipeType<?>> recipeTypes,
            DeferredRegister<RecipeSerializer<?>> recipeSerializers) {}

    private static volatile Registries registries;

    private MachineRegistryHook() {}

    public static synchronized void install(
            DeferredRegister<Block> blocks,
            DeferredRegister<Item> items,
            DeferredRegister<BlockEntityType<?>> blockEntities,
            DeferredRegister<MenuType<?>> menus,
            DeferredRegister<RecipeType<?>> recipeTypes,
            DeferredRegister<RecipeSerializer<?>> recipeSerializers) {
        if (registries != null) {
            throw new IllegalStateException("MachineRegistryHook already installed");
        }
        registries = new Registries(
                Objects.requireNonNull(blocks, "blocks"),
                Objects.requireNonNull(items, "items"),
                Objects.requireNonNull(blockEntities, "blockEntities"),
                Objects.requireNonNull(menus, "menus"),
                Objects.requireNonNull(recipeTypes, "recipeTypes"),
                Objects.requireNonNull(recipeSerializers, "recipeSerializers"));
    }

    public static boolean isInstalled() {
        return registries != null;
    }

    @SuppressWarnings("unchecked")
    public static <R extends Recipe<?>> RegistryObject<RecipeType<R>> registerRecipeType(String id) {
        DeferredRegister<RecipeType<?>> registry = require().recipeTypes();
        return (RegistryObject<RecipeType<R>>) (RegistryObject<?>)
                registry.register(id, (Supplier<RecipeType<?>>) (Supplier<?>) () -> RecipeType.simple(Ids.of(id)));
    }

    @SuppressWarnings("unchecked")
    public static <R extends Recipe<?>> RegistryObject<RecipeSerializer<R>> registerRecipeSerializer(
            String id, Supplier<RecipeSerializer<R>> factory) {
        DeferredRegister<RecipeSerializer<?>> registry = require().recipeSerializers();
        return (RegistryObject<RecipeSerializer<R>>)
                (RegistryObject<?>) registry.register(id, (Supplier<RecipeSerializer<?>>) (Supplier<?>) factory);
    }

    static DeferredRegister<Block> blocks() {
        return require().blocks();
    }

    static DeferredRegister<Item> items() {
        return require().items();
    }

    static DeferredRegister<BlockEntityType<?>> blockEntities() {
        return require().blockEntities();
    }

    static DeferredRegister<MenuType<?>> menus() {
        return require().menus();
    }

    private static Registries require() {
        Registries installed = registries;
        if (installed == null) {
            throw new IllegalStateException("MachineRegistryHook not installed");
        }
        return installed;
    }
}
