package com.murthinext.ae2pr.core.registry;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.ae2pr.api.util.ModLoadedCache;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.registries.ForgeRegistries;

public final class ModUpgrades {

    private static final String INTERFACE_GROUP = "group.ae2pr.interface.name";
    private static final String PROVIDER_GROUP = "group.ae2pr.pattern_provider.name";

    private static final List<AddonTargets> SUPER_STACK_ADDONS = List.of(
            new AddonTargets(
                    "ae2cs",
                    List.of(
                            "ender_interface",
                            "extended_ender_interface",
                            "integrated_interface",
                            "extended_integrated_interface",
                            "ender_interface_part",
                            "extended_ender_interface_part",
                            "integrated_interface_part",
                            "extended_integrated_interface_part"),
                    List.of(
                            "resonating_pattern_provider",
                            "extended_resonating_pattern_provider",
                            "simple_pattern_provider",
                            "mirror_pattern_provider",
                            "meteorite_pattern_provider",
                            "resonating_pattern_provider_part",
                            "extended_resonating_pattern_provider_part",
                            "simple_pattern_provider_part",
                            "mirror_pattern_provider_part",
                            "meteorite_pattern_provider_part")),
            new AddonTargets(
                    "expatternprovider",
                    List.of("ex_interface", "ex_interface_part", "oversize_interface", "oversize_interface_part"),
                    List.of("ex_pattern_provider", "ex_pattern_provider_part")),
            new AddonTargets(
                    "advanced_ae",
                    List.of(),
                    List.of(
                            "adv_pattern_provider",
                            "adv_pattern_provider_part",
                            "small_adv_pattern_provider",
                            "small_adv_pattern_provider_part")));

    private record AddonTargets(String modId, List<String> interfaces, List<String> providers) {}

    private ModUpgrades() {}

    public static void register() {
        registerBaseCards();
        registerDevices();
        registerMachines();
        registerSuperStackTargets();
    }

    private static void registerBaseCards() {
        BaseUpgradeCard.Registry.register(ModItems.PAST_BASE_CARD.get());
        BaseUpgradeCard.Registry.register(ModItems.AEV_BASE_CARD.get());
    }

    private static void registerDevices() {
        registerEmitter(ModItems.MULTI_LEVEL_EMITTER.get());
        registerEmitter(ModItems.MULTI_THRESHOLD_LEVEL_EMITTER.get());

        Upgrades.add(AEItems.FUZZY_CARD, ModItems.FILTER_CELL.get(), 1);

        ItemLike denseMatterCannon = ModItems.DENSE_MATTER_CANNON.get();
        Upgrades.add(AEItems.ENERGY_CARD, denseMatterCannon, 2);
        Upgrades.add(AEItems.FUZZY_CARD, denseMatterCannon, 1);
        Upgrades.add(AEItems.INVERTER_CARD, denseMatterCannon, 1);
        Upgrades.add(AEItems.VOID_CARD, denseMatterCannon, 1);
        Upgrades.add(AEItems.SPEED_CARD, denseMatterCannon, 4);
    }

    private static void registerEmitter(ItemLike emitter) {
        Upgrades.add(AEItems.FUZZY_CARD, emitter, 1);
        Upgrades.add(AEItems.CRAFTING_CARD, emitter, 1);
    }

    private static void registerMachines() {
        ItemLike pastSpeedCard = ModItems.PAST_SPEED_CARD.get();
        ItemLike pastParallelCard = ModItems.PAST_PARALLEL_CARD.get();
        ItemLike pastEnergyCard = ModItems.PAST_ENERGY_CARD.get();
        ItemLike aevSpeedCard = ModItems.AEV_SPEED_CARD.get();
        ItemLike aevParallelCard = ModItems.AEV_PARALLEL_CARD.get();
        ItemLike aevEnergyCard = ModItems.AEV_ENERGY_CARD.get();

        for (MachineDefinition<?> machine : ModMachines.all()) {
            if (machine instanceof MultiblockMachineDefinition<?> multiblock) {
                if (!multiblock.hasUpgradesTab()) {
                    continue;
                }
                int slots = MultiblockMachineDefinition.UPGRADE_SLOTS;
                Upgrades.add(AEItems.SPEED_CARD, multiblock.block(), slots);
                Upgrades.add(pastSpeedCard, multiblock.block(), slots);
                Upgrades.add(pastParallelCard, multiblock.block(), slots);
                Upgrades.add(pastEnergyCard, multiblock.block(), slots);
                Upgrades.add(aevSpeedCard, multiblock.block(), slots);
                Upgrades.add(aevParallelCard, multiblock.block(), slots);
                Upgrades.add(aevEnergyCard, multiblock.block(), slots);
            } else if (machine instanceof SingleblockMachineDefinition<?> singleblock) {
                int slots = singleblock.upgradeSlots();
                if (slots > 0) {
                    Upgrades.add(AEItems.SPEED_CARD, singleblock.block(), slots);
                }
            }
        }
    }

    private static void registerSuperStackTargets() {
        ItemLike card = ModItems.SUPER_STACK_CARD.get();
        registerSuperStackTarget(card, AEBlocks.INTERFACE, false);
        registerSuperStackTarget(card, AEParts.INTERFACE, false);
        registerSuperStackTarget(card, AEBlocks.PATTERN_PROVIDER, true);
        registerSuperStackTarget(card, AEParts.PATTERN_PROVIDER, true);

        for (AddonTargets addon : SUPER_STACK_ADDONS) {
            if (!new ModLoadedCache(addon.modId()).isLoaded()) {
                continue;
            }
            for (String path : addon.interfaces()) {
                registerSuperStackModItem(card, addon.modId(), path, false);
            }
            for (String path : addon.providers()) {
                registerSuperStackModItem(card, addon.modId(), path, true);
            }
        }
    }

    private static void registerSuperStackTarget(ItemLike card, ItemLike machine, boolean provider) {
        Upgrades.add(card, machine, 1, provider ? PROVIDER_GROUP : INTERFACE_GROUP);
        SuperStackSupport.trackMachine(machine, provider);
    }

    private static void registerSuperStackModItem(ItemLike card, String modId, String path, boolean provider) {
        Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(modId, path));
        if (item != null && item != Items.AIR) {
            registerSuperStackTarget(card, item, provider);
        }
    }
}
