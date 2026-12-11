package com.murthinext.ae2pr.core.datagen;

import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.def.LootSpec;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.List;
import java.util.Set;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.ApplyExplosionDecay;
import net.minecraft.world.level.storage.loot.functions.CopyNbtFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.providers.nbt.ContextNbtProvider;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.registries.RegistryObject;

/**
 * 掉落表：优先读取 BlockSet 的 LootSpec，机器等未接入的方块默认掉自己。
 */
public final class ModBlockLoot extends BlockLootSubProvider {

    public ModBlockLoot() {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags());
    }

    public static LootTableProvider provider(PackOutput output) {
        return new LootTableProvider(
                output,
                Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(ModBlockLoot::new, LootContextParamSets.BLOCK)));
    }

    @Override
    protected void generate() {
        for (RegistryObject<Block> entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (block.getLootTable() == BuiltInLootTables.EMPTY) {
                continue;
            }
            BlockSet<?> def = ModBlocks.byId(entry.getId().getPath());
            if (def == null) {
                dropSelf(block);
                continue;
            }
            addLoot(block, def.assets().loot());
        }
    }

    private void addLoot(Block block, LootSpec loot) {
        if (loot instanceof LootSpec.Self) {
            dropSelf(block);
        } else if (loot instanceof LootSpec.None) {
            // 无掉落表，noLootTable 已处理
        } else if (loot instanceof LootSpec.Ore ore) {
            add(block, createOreDrop(block, ore.drop().get().asItem()));
        } else if (loot instanceof LootSpec.CopperOre) {
            add(block, createCopperOreDrops(block));
        } else if (loot instanceof LootSpec.LapisOre) {
            add(block, createLapisOreDrops(block));
        } else if (loot instanceof LootSpec.SilkTouch silkTouch) {
            add(
                    block,
                    createSilkTouchDispatchTable(
                            block,
                            LootItem.lootTableItem(silkTouch.drop().get())
                                    .when(ExplosionCondition.survivesExplosion())));
        } else if (loot instanceof LootSpec.SilkTouchFortune fortune) {
            add(
                    block,
                    createSilkTouchDispatchTable(
                            block,
                            LootItem.lootTableItem(fortune.drop().get())
                                    .apply(SetItemCountFunction.setCount(ConstantValue.exactly(fortune.count())))
                                    .apply(ApplyBonusCount.addUniformBonusCount(Enchantments.BLOCK_FORTUNE))
                                    .apply(ApplyExplosionDecay.explosionDecay())));
        } else if (loot instanceof LootSpec.Budding budding) {
            add(
                    block,
                    createSilkTouchDispatchTable(
                            block,
                            LootItem.lootTableItem(budding.fallback().get())
                                    .when(ExplosionCondition.survivesExplosion())));
        } else if (loot instanceof LootSpec.Single single) {
            add(block, createSingleItemTable(single.drop().get()));
        } else if (loot instanceof LootSpec.Custom) {
            add(block, customLoot(block));
        } else {
            throw new IllegalStateException("Unknown loot spec for " + block);
        }
    }

    private LootTable.Builder customLoot(Block block) {
        if (block != ModBlocks.ME_PATTERN_BUFFER.get()) {
            throw new IllegalStateException("No custom loot implementation for " + block);
        }
        return LootTable.lootTable()
                .withPool(applyExplosionCondition(
                        block,
                        LootPool.lootPool()
                                .setRolls(ConstantValue.exactly(1.0F))
                                .add(LootItem.lootTableItem(block)
                                        .apply(CopyNbtFunction.copyData(ContextNbtProvider.BLOCK_ENTITY)
                                                .copy("shared_fluids", "BlockEntityTag.shared_fluids")))));
    }

    // 默认实现会遍历原版方块，为每个方块要求一张表
    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(RegistryObject::get).toList();
    }
}
