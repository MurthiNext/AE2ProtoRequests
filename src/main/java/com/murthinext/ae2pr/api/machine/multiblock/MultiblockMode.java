package com.murthinext.ae2pr.api.machine.multiblock;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.util.TextUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

public interface MultiblockMode {

    String machineId();

    default String id() {
        return TextUtils.lowerName((Enum<?>) this);
    }

    default MultiblockMode next() {
        Enum<?> self = (Enum<?>) this;
        Object[] constants = self.getDeclaringClass().getEnumConstants();
        if (constants == null || constants.length == 0) {
            return this;
        }
        for (int i = 0; i < constants.length; i++) {
            if (constants[i] == self) {
                return (MultiblockMode) constants[(i + 1) % constants.length];
            }
        }
        return this;
    }

    default String translationKey() {
        return "gui.ae2pr." + machineId() + ".mode." + id();
    }

    @Nullable
    RecipeSpec recipe();

    // RecipeSpec 型模式由所属机器定义绑定，原生配方型模式直接返回 AE2 配方类型
    RecipeType<?> recipeType();

    default ResourceLocation recipeTypeId() {
        return Ids.of(machineId() + "_" + id());
    }

    default ResourceLocation recipeId(String name) {
        return Ids.of(machineId() + "/" + id() + "/" + name);
    }

    default Component displayName() {
        return Component.translatable(translationKey());
    }
}
