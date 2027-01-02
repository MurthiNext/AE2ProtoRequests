package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.machine.applied_energy_battery_station.AppliedEnergyBatteryStation;
import com.murthinext.ae2pr.machine.crystal_assembly_line.CrystalAssemblyLine;
import com.murthinext.ae2pr.machine.crystal_reaction_chamber.CrystalReactionChamber;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import com.murthinext.ae2pr.machine.crystal_workstation.CrystalWorkstation;
import com.murthinext.ae2pr.machine.filter_press.FilterPress;
import com.murthinext.ae2pr.machine.geo_prospector.GeoProspector;
import com.murthinext.ae2pr.machine.high_reactivity_lava_smelter.HighReactivityLavaSmelter;
import com.murthinext.ae2pr.machine.integrated_mass_fabricator.IntegratedMassFabricator;
import com.murthinext.ae2pr.machine.jig.Jig;
import com.murthinext.ae2pr.machine.matter_energy_conversion_tower.MatterEnergyConversionTower;
import com.murthinext.ae2pr.machine.matter_phase_transformer.MatterPhaseTransformer;
import com.murthinext.ae2pr.machine.matter_refining_pool.MatterRefiningPool;
import com.murthinext.ae2pr.machine.multi_factory.MultiFactory;
import com.murthinext.ae2pr.machine.naming_factory.NamingFactory;
import com.murthinext.ae2pr.machine.ore_processing_terminal.OreProcessingTerminal;
import java.util.List;

public final class ModMachines {

    private static List<MachineDefinition<?>> machines;

    private ModMachines() {}

    // 由模组构造阶段显式引导，避免首次访问落在注册事件之后
    public static synchronized void register() {
        if (machines != null) {
            throw new IllegalStateException("ModMachines already registered");
        }
        machines = List.of(
                FilterPress.register(),
                Jig.register(),
                CrystalReactionChamber.register(),
                CrystalAssemblyLine.register(),
                MatterPhaseTransformer.register(),
                HighReactivityLavaSmelter.register(),
                CrystalWorkstation.register(),
                MultiFactory.register(),
                IntegratedMassFabricator.register(),
                MatterRefiningPool.register(),
                OreProcessingTerminal.register(),
                AppliedEnergyBatteryStation.register(),
                MatterEnergyConversionTower.register(),
                NamingFactory.register(),
                GeoProspector.register(),
                CrystalReactor.register());
    }

    public static MultiblockMachineDefinition<?> filterPress() {
        return FilterPress.definition();
    }

    public static MultiblockMachineDefinition<?> jig() {
        return Jig.definition();
    }

    public static MultiblockMachineDefinition<?> crystalReactionChamber() {
        return CrystalReactionChamber.definition();
    }

    public static MultiblockMachineDefinition<?> crystalAssemblyLine() {
        return CrystalAssemblyLine.definition();
    }

    public static MultiblockMachineDefinition<?> matterPhaseTransformer() {
        return MatterPhaseTransformer.definition();
    }

    public static MultiblockMachineDefinition<?> highReactivityLavaSmelter() {
        return HighReactivityLavaSmelter.definition();
    }

    public static MultiblockMachineDefinition<?> crystalWorkstation() {
        return CrystalWorkstation.definition();
    }

    public static MultiblockMachineDefinition<?> multiFactory() {
        return MultiFactory.definition();
    }

    public static MultiblockMachineDefinition<?> integratedMassFabricator() {
        return IntegratedMassFabricator.definition();
    }

    public static SingleblockMachineDefinition<?> namingFactory() {
        return NamingFactory.definition();
    }

    public static SingleblockMachineDefinition<?> geoProspector() {
        return GeoProspector.definition();
    }

    public static MultiblockMachineDefinition<?> matterRefiningPool() {
        return MatterRefiningPool.definition();
    }

    public static MultiblockMachineDefinition<?> oreProcessingTerminal() {
        return OreProcessingTerminal.definition();
    }

    public static MultiblockMachineDefinition<?> appliedEnergyBatteryStation() {
        return AppliedEnergyBatteryStation.definition();
    }

    public static MultiblockMachineDefinition<?> matterEnergyConversionTower() {
        return MatterEnergyConversionTower.definition();
    }

    public static List<MachineDefinition<?>> all() {
        if (machines == null) {
            throw new IllegalStateException("ModMachines not registered");
        }
        return machines;
    }
}
