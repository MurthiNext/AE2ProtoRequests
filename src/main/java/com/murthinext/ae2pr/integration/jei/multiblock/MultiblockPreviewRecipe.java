package com.murthinext.ae2pr.integration.jei.multiblock;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

public record MultiblockPreviewRecipe(
        ResourceLocation id,
        Component title,
        Block controller,
        MultiblockPattern pattern,
        IntSupplier maxRepeatSlices) {

    public static List<MultiblockPreviewRecipe> recipes() {
        List<MultiblockPreviewRecipe> result = new ArrayList<>();
        for (MachineDefinition<?> definition : ModMachines.all()) {
            if (definition instanceof MultiblockMachineDefinition<?> multiblock) {
                result.add(of(multiblock));
            }
        }
        MultiblockPattern reactor = CrystalReactor.pattern();
        result.add(of("crystal_reactor", CrystalReactor.definition().block(), reactor, reactor::maxRepeatSlices));
        return List.copyOf(result);
    }

    public List<ItemStack> ingredients() {
        return pattern.usedSymbols().stream()
                .map(pattern::predicate)
                .distinct()
                .flatMap(predicate -> predicate.previewBlocks().stream())
                .distinct()
                .filter(block -> block.asItem() != Items.AIR)
                .map(ItemStack::new)
                .toList();
    }

    public List<ItemStack> defaultMaterials() {
        Map<Block, Integer> totals = new LinkedHashMap<>();
        for (Map.Entry<Character, Integer> entry :
                pattern.symbolCounts(pattern.minRepeatSlices()).entrySet()) {
            List<Block> candidates = pattern.predicate(entry.getKey()).previewBlocks();
            if (!candidates.isEmpty() && candidates.get(0).asItem() != Items.AIR) {
                totals.merge(candidates.get(0), entry.getValue(), Integer::sum);
            }
        }
        return totals.entrySet().stream()
                .map(entry -> new ItemStack(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static MultiblockPreviewRecipe of(MultiblockMachineDefinition<?> machine) {
        AbstractStructureFacade structure = machine.structure();
        return of(machine.id(), machine.block(), structure.pattern(), structure::maxRepeatSlices);
    }

    private static MultiblockPreviewRecipe of(
            String name, Block controller, MultiblockPattern pattern, IntSupplier maxRepeatSlices) {
        return new MultiblockPreviewRecipe(
                Ids.of("multiblock/" + name),
                Component.translatable("jei.ae2pr.multiblock.structure." + name),
                controller,
                pattern,
                maxRepeatSlices);
    }
}
