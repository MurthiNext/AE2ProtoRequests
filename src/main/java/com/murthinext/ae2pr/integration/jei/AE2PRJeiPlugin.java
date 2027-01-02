package com.murthinext.ae2pr.integration.jei;

import appeng.recipes.handlers.ChargerRecipe;
import appeng.recipes.handlers.InscriberRecipe;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.client.AbstractMachineScreen;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import com.murthinext.ae2pr.api.mining.MiningEngineHook;
import com.murthinext.ae2pr.api.mining.MiningPoolSnapshot;
import com.murthinext.ae2pr.core.mining.MiningPoolManager;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.core.registry.ModRecipes;
import com.murthinext.ae2pr.integration.jei.category.*;
import com.murthinext.ae2pr.integration.jei.multiblock.MultiblockPreviewRecipe;
import com.murthinext.ae2pr.integration.jei.transfer.MultiblockPatternTransferHandler;
import com.murthinext.ae2pr.integration.jei.transfer.MultiblockRecipePatternTransferHandler;
import com.murthinext.ae2pr.machine.matter_phase_transformer.MatterPhaseTransformer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

@JeiPlugin
public class AE2PRJeiPlugin implements IModPlugin {

    private static final mezz.jei.api.recipe.RecipeType<InscriberRecipe> AE2_INSCRIBER =
            mezz.jei.api.recipe.RecipeType.create("ae2", "inscriber", InscriberRecipe.class);
    private static final mezz.jei.api.recipe.RecipeType<ChargerRecipe> AE2_CHARGER =
            mezz.jei.api.recipe.RecipeType.create("ae2", "charger", ChargerRecipe.class);

    @Nullable
    private static Map<RecipeType<?>, mezz.jei.api.recipe.RecipeType<?>> recipeTypes;

    @Nullable
    private static IJeiRuntime jeiRuntime;

    private static MiningPoolSnapshot appliedMiningSnapshot = MiningPoolSnapshot.EMPTY;
    private static List<SemiVoidMiningCategory.Recipe> registeredMiningRecipes = List.of();
    private static final Set<SemiVoidMiningCategory.Recipe> everAddedMiningRecipes = new HashSet<>();
    private static boolean miningListenerRegistered;

    private record MachineCategory(
            mezz.jei.api.recipe.RecipeType<?> jeiType,
            RecipeType<?> vanillaType,
            Function<IGuiHelper, IRecipeCategory<?>> factory,
            ItemStack catalyst) {}

    private static List<MachineCategory> machines() {
        return List.of(
                new MachineCategory(
                        JigCategory.RECIPE_TYPE,
                        ModMachines.jig().recipeType(),
                        JigCategory::new,
                        ModMachines.jig().item().getDefaultInstance()),
                new MachineCategory(
                        FilterPressCategory.RECIPE_TYPE,
                        ModMachines.filterPress().recipeType(),
                        FilterPressCategory::new,
                        ModMachines.filterPress().item().getDefaultInstance()),
                new MachineCategory(
                        CrystalReactionChamberCategory.RECIPE_TYPE,
                        ModMachines.crystalReactionChamber().recipeType(),
                        CrystalReactionChamberCategory::new,
                        ModMachines.crystalReactionChamber().item().getDefaultInstance()),
                new MachineCategory(
                        HighReactivityLavaSmelterCategory.RECIPE_TYPE,
                        ModMachines.highReactivityLavaSmelter().recipeType(),
                        HighReactivityLavaSmelterCategory::new,
                        ModMachines.highReactivityLavaSmelter().item().getDefaultInstance()),
                phaseTransformerCategory(MatterPhaseTransformer.MELTING),
                phaseTransformerCategory(MatterPhaseTransformer.MIXING),
                new MachineCategory(
                        IntegratedMassFabricatorCategory.RECIPE_TYPE,
                        ModMachines.integratedMassFabricator().recipeType(),
                        IntegratedMassFabricatorCategory::new,
                        ModMachines.integratedMassFabricator().item().getDefaultInstance()),
                new MachineCategory(
                        MatterEnergyConversionTowerCategory.RECIPE_TYPE,
                        ModMachines.matterEnergyConversionTower().recipeType(),
                        MatterEnergyConversionTowerCategory::new,
                        ModMachines.matterEnergyConversionTower().item().getDefaultInstance()),
                new MachineCategory(
                        CrystalAssemblyLineCategory.RECIPE_TYPE,
                        ModMachines.crystalAssemblyLine().recipeType(),
                        CrystalAssemblyLineCategory::new,
                        ModMachines.crystalAssemblyLine().block().asItem().getDefaultInstance()));
    }

    private static MachineCategory phaseTransformerCategory(MultiblockMode mode) {
        return new MachineCategory(
                MatterPhaseTransformerCategory.recipeType(mode),
                mode.recipeType(),
                helper -> new MatterPhaseTransformerCategory(helper, mode),
                ModMachines.matterPhaseTransformer().item().getDefaultInstance());
    }

    private static List<MultiblockMode> workstationModes() {
        return ModMachines.crystalWorkstation().modes();
    }

    @Override
    public ResourceLocation getPluginUid() {
        return Ids.of("machines");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        for (MachineCategory machine : machines()) {
            registration.addRecipeCategories(machine.factory().apply(guiHelper));
        }
        for (MultiblockMode mode : workstationModes()) {
            registration.addRecipeCategories(new CrystalWorkstationCategory(guiHelper, mode));
        }
        registration.addRecipeCategories(new MultiblockPreviewCategory(guiHelper));
        registration.addRecipeCategories(new ComplexWorldInteractionCategory(guiHelper));
        registration.addRecipeCategories(new SpecialWorldInteractionCategory(guiHelper));
        registration.addRecipeCategories(new SemiVoidMiningCategory(guiHelper));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (MachineCategory machine : machines()) {
            addRecipes(registration, machine.jeiType(), machine.vanillaType());
        }
        for (MultiblockMode mode : workstationModes()) {
            addRecipes(registration, CrystalWorkstationCategory.recipeType(mode), mode.recipeType());
        }
        registration.addRecipes(MultiblockPreviewCategory.RECIPE_TYPE, MultiblockPreviewRecipe.recipes());
        addRecipes(
                registration,
                ComplexWorldInteractionCategory.RECIPE_TYPE,
                ModRecipes.COMPLEX_WORLD_INTERACTION_TYPE.get());
        registration.addRecipes(SpecialWorldInteractionCategory.RECIPE_TYPE, SpecialWorldInteractionCategory.guides());
        MiningPoolSnapshot snapshot = MiningEngineHook.clientSnapshot();
        List<SemiVoidMiningCategory.Recipe> miningRecipes = SemiVoidMiningCategory.buildRecipes(snapshot);
        appliedMiningSnapshot = snapshot;
        registeredMiningRecipes = miningRecipes;
        everAddedMiningRecipes.clear();
        everAddedMiningRecipes.addAll(miningRecipes);
        if (!miningRecipes.isEmpty()) {
            registration.addRecipes(SemiVoidMiningCategory.RECIPE_TYPE, miningRecipes);
        }
        if (!miningListenerRegistered) {
            miningListenerRegistered = true;
            MiningPoolManager.addClientSnapshotListener(AE2PRJeiPlugin::onMiningSnapshotUpdated);
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
        MiningPoolSnapshot current = MiningEngineHook.clientSnapshot();
        if (!current.equals(appliedMiningSnapshot)) {
            onMiningSnapshotUpdated(current);
        }
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntime = null;
        appliedMiningSnapshot = MiningPoolSnapshot.EMPTY;
        registeredMiningRecipes = List.of();
        everAddedMiningRecipes.clear();
    }

    private static void onMiningSnapshotUpdated(MiningPoolSnapshot snapshot) {
        IJeiRuntime runtime = jeiRuntime;
        if (runtime == null || snapshot.equals(appliedMiningSnapshot)) {
            return;
        }
        List<SemiVoidMiningCategory.Recipe> updated = SemiVoidMiningCategory.buildRecipes(snapshot);
        Set<SemiVoidMiningCategory.Recipe> prevSet = Set.copyOf(registeredMiningRecipes);
        Set<SemiVoidMiningCategory.Recipe> nextSet = Set.copyOf(updated);

        List<SemiVoidMiningCategory.Recipe> toHide = new ArrayList<>();
        for (SemiVoidMiningCategory.Recipe oldRecipe : registeredMiningRecipes) {
            if (!nextSet.contains(oldRecipe)) {
                toHide.add(oldRecipe);
            }
        }
        List<SemiVoidMiningCategory.Recipe> toUnhide = new ArrayList<>();
        List<SemiVoidMiningCategory.Recipe> toAdd = new ArrayList<>();
        for (SemiVoidMiningCategory.Recipe nextRecipe : updated) {
            if (!everAddedMiningRecipes.contains(nextRecipe)) {
                toAdd.add(nextRecipe);
            } else if (!prevSet.contains(nextRecipe)) {
                toUnhide.add(nextRecipe);
            }
        }

        if (!toHide.isEmpty()) {
            runtime.getRecipeManager().hideRecipes(SemiVoidMiningCategory.RECIPE_TYPE, toHide);
        }
        if (!toUnhide.isEmpty()) {
            runtime.getRecipeManager().unhideRecipes(SemiVoidMiningCategory.RECIPE_TYPE, toUnhide);
        }
        if (!toAdd.isEmpty()) {
            runtime.getRecipeManager().addRecipes(SemiVoidMiningCategory.RECIPE_TYPE, toAdd);
            everAddedMiningRecipes.addAll(toAdd);
        }
        if (!updated.isEmpty()) {
            runtime.getRecipeManager().unhideRecipeCategory(SemiVoidMiningCategory.RECIPE_TYPE);
        }
        appliedMiningSnapshot = snapshot;
        registeredMiningRecipes = updated;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineCategory machine : machines()) {
            addCatalyst(registration, machine.jeiType(), machine.catalyst());
        }
        ItemStack workstation = ModMachines.crystalWorkstation().item().getDefaultInstance();
        addCatalyst(registration, CrystalWorkstationCategory.ETCHING, workstation);
        addCatalyst(registration, CrystalWorkstationCategory.CUTTING, workstation);
        ItemStack multiFactory = ModMachines.multiFactory().item().getDefaultInstance();
        addCatalyst(registration, AE2_INSCRIBER, multiFactory);
        addCatalyst(registration, AE2_CHARGER, multiFactory);
        addCatalyst(
                registration,
                SemiVoidMiningCategory.RECIPE_TYPE,
                ModMachines.geoProspector().item().getDefaultInstance());
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        for (MachineCategory machine : machines()) {
            addMultiblockTransferHandler(registration, machine.jeiType());
        }
        for (MultiblockMode mode : workstationModes()) {
            addMultiblockTransferHandler(registration, CrystalWorkstationCategory.recipeType(mode));
        }
        registration.addRecipeTransferHandler(
                new MultiblockPatternTransferHandler(), MultiblockPreviewCategory.RECIPE_TYPE);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addMultiblockTransferHandler(
            IRecipeTransferRegistration registration, mezz.jei.api.recipe.RecipeType<?> jeiType) {
        if (!SimpleMultiblockRecipe.class.isAssignableFrom(jeiType.getRecipeClass())) {
            return;
        }
        mezz.jei.api.recipe.RecipeType<SimpleMultiblockRecipe> type =
                (mezz.jei.api.recipe.RecipeType<SimpleMultiblockRecipe>) (mezz.jei.api.recipe.RecipeType) jeiType;
        registration.addRecipeTransferHandler(new MultiblockRecipePatternTransferHandler(type), type);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(AbstractMachineScreen.class, new MachineGuiHandler());
    }

    // 原版配方类型到 JEI 分类的映射
    @Nullable
    public static mezz.jei.api.recipe.RecipeType<?> recipeTypeFor(@Nullable RecipeType<?> vanillaType) {
        if (vanillaType == null) {
            return null;
        }
        if (recipeTypes == null) {
            recipeTypes = buildRecipeTypes();
        }
        return recipeTypes.get(vanillaType);
    }

    private static Map<RecipeType<?>, mezz.jei.api.recipe.RecipeType<?>> buildRecipeTypes() {
        Map<RecipeType<?>, mezz.jei.api.recipe.RecipeType<?>> types = new HashMap<>();
        for (MachineCategory machine : machines()) {
            types.put(machine.vanillaType(), machine.jeiType());
        }
        for (MultiblockMode mode : workstationModes()) {
            types.put(mode.recipeType(), CrystalWorkstationCategory.recipeType(mode));
        }
        types.put(InscriberRecipe.TYPE, AE2_INSCRIBER);
        types.put(ChargerRecipe.TYPE, AE2_CHARGER);
        return types;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addRecipes(
            IRecipeRegistration registration, mezz.jei.api.recipe.RecipeType<?> jeiType, RecipeType<?> vanillaType) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Collection<?> recipes = level.getRecipeManager().getAllRecipesFor((RecipeType) vanillaType);
        registration.addRecipes((mezz.jei.api.recipe.RecipeType) jeiType, List.copyOf(recipes));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addCatalyst(
            IRecipeCatalystRegistration registration, mezz.jei.api.recipe.RecipeType<?> jeiType, ItemStack catalyst) {
        registration.addRecipeCatalysts((mezz.jei.api.recipe.RecipeType) jeiType, catalyst);
    }
}
