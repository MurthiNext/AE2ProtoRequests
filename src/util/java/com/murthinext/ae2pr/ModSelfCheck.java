package com.murthinext.ae2pr;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.MachineRegistryHook;
import com.murthinext.ae2pr.api.machine.MachineStatsHook;
import com.murthinext.ae2pr.api.machine.MachineTuningHook;
import com.murthinext.ae2pr.api.machine.multiblock.CollapseHook;
import com.murthinext.ae2pr.api.multiblock.ExternalPartHook;
import com.murthinext.ae2pr.api.multiblock.StructureHook;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.ae2pr.api.upgrade.UpgradeModifierHook;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.loading.FMLLoader;

public final class ModSelfCheck {

    private ModSelfCheck() {}

    public static void run() {
        if (FMLLoader.isProduction()) {
            return;
        }
        List<String> missing = new ArrayList<>();
        if (!MachineRegistryHook.isInstalled()) {
            missing.add("MachineRegistryHook");
        }
        if (!MachineTuningHook.isInstalled()) {
            missing.add("MachineTuningHook");
        }
        if (!MachineStatsHook.isInstalled()) {
            missing.add("MachineStatsHook");
        }
        if (!CollapseHook.isInstalled()) {
            missing.add("CollapseHook");
        }
        if (!UpgradeModifierHook.isInstalled()) {
            missing.add("UpgradeModifierHook");
        }
        if (!StructureHook.isInstalled()) {
            missing.add("StructureHook");
        }
        if (!ExternalPartHook.isInstalled()) {
            missing.add("ExternalPartHook");
        }
        if (BaseUpgradeCard.Registry.all().isEmpty()) {
            missing.add("BaseUpgradeCard.Registry");
        }
        List<MachineDefinition<?>> machines = ModMachines.all();
        if (machines.isEmpty()) {
            missing.add("ModMachines.all()");
        }
        for (MachineDefinition<?> machine : machines) {
            if (!machine.blockHolder().isPresent()) {
                missing.add(machine.id() + ".block");
            }
            if (!machine.itemHolder().isPresent()) {
                missing.add(machine.id() + ".item");
            }
            if (!machine.blockEntityTypeHolder().isPresent()) {
                missing.add(machine.id() + ".blockEntityType");
            }
        }
        List<Block> parts;
        try {
            parts = StructureHook.parts();
        } catch (IllegalStateException exception) {
            missing.add(exception.getMessage());
            parts = List.of();
        }
        if (parts.isEmpty()) {
            missing.add("StructureHook.parts");
        }
        if (ModNetwork.messageCount() <= 0) {
            missing.add("ModNetwork messages");
        }
        StoryFunctions.ensureBuiltins();
        if (StoryFunctions.all().isEmpty()) {
            missing.add("StoryFunctions");
        }
        try {
            StoryPack builtIn = StoryPack.loadBuiltIn();
            if (!builtIn.digest().isValid()) {
                missing.add("StoryPack built-in digest");
            }
        } catch (IOException | RuntimeException exception) {
            missing.add("StoryPack built-in: " + exception.getMessage());
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("AE2PR self-check failed: " + String.join(", ", missing));
        }
        ae2pr.LOGGER.info(
                "AE2PR self-check passed: {} machines, {} structure parts, {} packets",
                machines.size(),
                parts.size(),
                ModNetwork.messageCount());
    }
}
