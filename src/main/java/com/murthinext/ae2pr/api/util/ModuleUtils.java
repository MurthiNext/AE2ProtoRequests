package com.murthinext.ae2pr.api.util;

import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleProvider;
import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

public final class ModuleUtils {

    private ModuleUtils() {}

    // 满足要求的模块方块，按等级升序排列
    public static List<ItemStack> candidates(ModuleRequirement requirement) {
        List<Block> blocks = new ArrayList<>();
        for (Block block : ForgeRegistries.BLOCKS.getValues()) {
            if (block instanceof ModuleProvider provider) {
                ModuleDefinition definition = provider.moduleDefinition();
                if (definition.type().equals(requirement.type()) && definition.level() >= requirement.minLevel()) {
                    blocks.add(block);
                }
            }
        }
        blocks.sort(Comparator.comparingInt(
                block -> ((ModuleProvider) block).moduleDefinition().level()));
        List<ItemStack> stacks = new ArrayList<>(blocks.size());
        for (Block block : blocks) {
            if (block.asItem() != Items.AIR) {
                stacks.add(new ItemStack(block));
            }
        }
        return stacks;
    }
}
