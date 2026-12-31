package com.murthinext.ae2pr.integration.jei.transfer;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.jeirei.EncodingHelper;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.recipe.FluidInput;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemInput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import com.murthinext.ae2pr.api.util.ModuleUtils;
import com.murthinext.ae2pr.core.config.ClientConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("removal")
public class MultiblockRecipePatternTransferHandler
        implements IRecipeTransferHandler<PatternEncodingTermMenu, SimpleMultiblockRecipe> {

    private final RecipeType<SimpleMultiblockRecipe> recipeType;

    public MultiblockRecipePatternTransferHandler(RecipeType<SimpleMultiblockRecipe> recipeType) {
        this.recipeType = recipeType;
    }

    @Override
    public Class<? extends PatternEncodingTermMenu> getContainerClass() {
        return PatternEncodingTermMenu.class;
    }

    @Override
    public Optional<MenuType<PatternEncodingTermMenu>> getMenuType() {
        return Optional.of(PatternEncodingTermMenu.TYPE);
    }

    @Override
    public RecipeType<SimpleMultiblockRecipe> getRecipeType() {
        return recipeType;
    }

    @Nullable
    @Override
    public IRecipeTransferError transferRecipe(
            PatternEncodingTermMenu menu,
            SimpleMultiblockRecipe recipe,
            IRecipeSlotsView slotsView,
            Player player,
            boolean maxTransfer,
            boolean doTransfer) {
        if (!doTransfer) {
            return null;
        }
        EncodingHelper.encodeProcessingRecipe(menu, inputs(recipe), outputs(recipe));
        return null;
    }

    private static List<List<GenericStack>> inputs(SimpleMultiblockRecipe recipe) {
        List<List<GenericStack>> inputs = new ArrayList<>();
        boolean blockCatalyst = ClientConfig.BLOCK_TRANSFER_CATALYST.get();
        for (ItemInput input : recipe.getItemInputs()) {
            if (blockCatalyst && input.catalyst()) {
                continue;
            }
            List<GenericStack> candidates = input.stacks().stream()
                    .map(GenericStack::fromItemStack)
                    .filter(Objects::nonNull)
                    .toList();
            if (!candidates.isEmpty()) {
                inputs.add(candidates);
            }
        }
        for (FluidInput fluid : recipe.getFluidInputs()) {
            if (blockCatalyst && fluid.catalyst()) {
                continue;
            }
            GenericStack fluidStack = GenericStack.fromFluidStack(fluid.stack());
            if (fluidStack != null) {
                inputs.add(List.of(fluidStack));
            }
        }
        if (!ClientConfig.BLOCK_TRANSFER_MODULE.get()) {
            for (ModuleRequirement requirement : recipe.getModuleRequirements()) {
                List<GenericStack> candidates = ModuleUtils.candidates(requirement).stream()
                        .map(GenericStack::fromItemStack)
                        .filter(Objects::nonNull)
                        .toList();
                if (!candidates.isEmpty()) {
                    inputs.add(candidates);
                }
            }
        }
        return inputs;
    }

    private static List<GenericStack> outputs(SimpleMultiblockRecipe recipe) {
        List<GenericStack> outputs = new ArrayList<>();
        for (ItemOutput output : recipe.getItemOutputs()) {
            GenericStack stack = GenericStack.fromItemStack(output.stack());
            if (stack != null) {
                outputs.add(stack);
            }
        }
        for (FluidOutput output : recipe.getFluidOutputs()) {
            GenericStack stack = GenericStack.fromFluidStack(output.stack());
            if (stack != null) {
                outputs.add(stack);
            }
        }
        return outputs;
    }
}
