package com.murthinext.ae2pr.machine.multi_factory;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractModeMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

final class Controller extends AbstractModeMultiblockControllerBlockEntity<OperatingMode> {

    @Nullable
    private RecipeManager cachedManager;

    @Nullable
    private OperatingMode cachedMode;

    private List<MultiblockRecipe> cachedWrapped = List.of();

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected List<MultiblockRecipe> recipes() {
        if (level == null) {
            return List.of();
        }
        RecipeManager manager = level.getRecipeManager();
        OperatingMode mode = getMode();
        if (manager == cachedManager && mode == cachedMode) {
            return cachedWrapped;
        }
        List<MultiblockRecipe> wrapped = new ArrayList<>();
        List<? extends Recipe<?>> all =
                (List<? extends Recipe<?>>) (List<?>) manager.getAllRecipesFor((RecipeType) mode.recipeType());
        for (Recipe<?> recipe : all) {
            RecipeAdapter adapter = RecipeAdapter.wrap(recipe, mode);
            if (adapter != null) {
                wrapped.add(adapter);
            }
        }
        wrapped.sort(AbstractMultiblockControllerBlockEntity::compareRecipePriority);
        cachedManager = manager;
        cachedMode = mode;
        cachedWrapped = List.copyOf(wrapped);
        return cachedWrapped;
    }

    @Override
    @Nullable
    protected MultiblockRecipe resolveRecipe(ResourceLocation id) {
        if (level == null) {
            return null;
        }
        return RecipeAdapter.wrap(level.getRecipeManager().byKey(id).orElse(null), getMode());
    }

    @Override
    protected boolean isRecipeApplicable(MultiblockRecipe recipe) {
        return super.isRecipeApplicable(recipe)
                && recipe instanceof RecipeAdapter wrapped
                && wrapped.mode() == getMode();
    }

    @Override
    public BlockPos getCorePos() {
        return Structure.corePos(worldPosition, getFacing(), isMirrorFront());
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(getCorePos()).inflate(2.0);
    }
}
