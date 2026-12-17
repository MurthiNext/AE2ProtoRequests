package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.recipe.AbstractRecipe;
import com.murthinext.ae2pr.api.recipe.FluidInput;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractMultiblockRecipe extends AbstractRecipe implements MultiblockRecipe {

    private final List<FluidInput> fluidInputs;
    private final List<ItemOutput> itemOutputs;
    private final List<FluidOutput> fluidOutputs;
    private final int duration;
    private final List<ModuleRequirement> moduleRequirements;
    private final Map<String, Integer> extraRequirements;

    @Nullable
    private final Double energy;

    protected AbstractMultiblockRecipe(ResourceLocation id, RecipeDraft draft) {
        super(id, draft.itemInputs());
        this.fluidInputs = draft.fluidInputs();
        this.itemOutputs = draft.itemOutputs();
        this.fluidOutputs = draft.fluidOutputs();
        this.duration = draft.duration();
        this.energy = draft.energy();
        this.moduleRequirements = draft.moduleRequirements();
        this.extraRequirements = draft.extraRequirements();
    }

    @Override
    public final ResourceLocation getRecipeId() {
        return getId();
    }

    public final RecipeDraft toDraft() {
        return new RecipeDraft(
                getItemInputs(),
                fluidInputs,
                itemOutputs,
                fluidOutputs,
                duration,
                energy,
                moduleRequirements,
                extraRequirements);
    }

    @Override
    public final List<FluidInput> getFluidInputs() {
        return fluidInputs;
    }

    @Override
    public final List<ItemOutput> getItemOutputs() {
        return itemOutputs;
    }

    @Override
    public final List<FluidOutput> getFluidOutputs() {
        return fluidOutputs;
    }

    @Override
    public final int getDuration() {
        return duration;
    }

    @Override
    public final double getEnergyPerParallel() {
        return energy != null ? energy : 0.0D;
    }

    @Override
    public final List<ModuleRequirement> getModuleRequirements() {
        return moduleRequirements;
    }

    @Override
    public final int getExtraRequirement(ExtraRequirement requirement) {
        return extraRequirements.getOrDefault(requirement.key(), requirement.defaultValue());
    }
}
