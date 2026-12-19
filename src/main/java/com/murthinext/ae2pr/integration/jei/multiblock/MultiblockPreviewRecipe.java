package com.murthinext.ae2pr.integration.jei.multiblock;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.Mirror;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
        MultiblockPattern reactor = CrystalReactor.pattern();
        return List.of(
                of(ModMachines.crystalAssemblyLine()),
                of(ModMachines.crystalReactionChamber()),
                of(ModMachines.crystalWorkstation()),
                of(ModMachines.jig()),
                of(ModMachines.filterPress()),
                of(ModMachines.highReactivityLavaSmelter()),
                of(ModMachines.matterPhaseTransformer()),
                of(ModMachines.multiFactory()),
                of(ModMachines.integratedMassFabricator()),
                of(ModMachines.matterRefiningPool()),
                of(ModMachines.appliedEnergyBatteryStation()),
                of("crystal_reactor", CrystalReactor.definition().block(), reactor, reactor::maxRepeatSlices));
    }

    public List<ItemStack> ingredients() {
        return pattern
                .patternCells(BlockPos.ZERO, Direction.NORTH, Direction.UP, Mirror.NONE, pattern.minRepeatSlices())
                .stream()
                .map(cell -> pattern.predicate(cell.symbol()))
                .distinct()
                .flatMap(predicate -> predicate.previewBlocks().stream())
                .distinct()
                .filter(block -> block.asItem() != Items.AIR)
                .map(ItemStack::new)
                .toList();
    }

    public List<ItemStack> defaultMaterials() {
        Map<Block, Integer> totals = new LinkedHashMap<>();
        for (MultiblockPattern.PatternCell cell : pattern.patternCells(
                BlockPos.ZERO, Direction.NORTH, Direction.UP, Mirror.NONE, pattern.minRepeatSlices())) {
            List<Block> candidates = pattern.predicate(cell.symbol()).previewBlocks();
            if (!candidates.isEmpty() && candidates.get(0).asItem() != Items.AIR) {
                totals.merge(candidates.get(0), 1, Integer::sum);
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
