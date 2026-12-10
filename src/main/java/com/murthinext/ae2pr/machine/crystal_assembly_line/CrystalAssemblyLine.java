package com.murthinext.ae2pr.machine.crystal_assembly_line;

import com.murthinext.ae2pr.api.BlockProperties;
import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.RecipeSpec;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.recipe.AbstractMultiblockRecipe;
import com.murthinext.ae2pr.api.recipe.RecipeDraft;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class CrystalAssemblyLine {

    public static final int MIN_REPEAT_SLICES = 3;
    public static final int MAX_REPEAT_SLICES = ExtraConfig.CRYSTAL_ASSEMBLY_LINE_MAX_REPEAT_SLICES;
    public static final BooleanProperty UNIT_ACTIVE = UnitBlock.ACTIVE;

    private static MultiblockMachineDefinition<Controller> definition;

    private CrystalAssemblyLine() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("crystal_assembly_line", Controller.class)
                .controller(Controller::new)
                .properties(BlockProperties::metal)
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> ExtraConfig.CRYSTAL_ASSEMBLY_LINE_BASE_PARALLEL)
                .parallelPerRepeatSlice(() -> ExtraConfig.CRYSTAL_ASSEMBLY_LINE_PARALLEL_PER_REPEAT_SLICE)
                .recipe(RecipeSpec.custom("crystal_assembly_line", Serializer::new))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return Objects.requireNonNull(definition, "Crystal assembly line not registered");
    }

    public static Block createUnit() {
        return new UnitBlock();
    }

    public static Block createModule(ModuleDefinition module) {
        return new ModuleBlock(module);
    }

    public static boolean isUnit(Block block) {
        return block instanceof UnitBlock;
    }

    public static final class Recipe extends AbstractMultiblockRecipe {

        private final List<ModuleRequirement> moduleRequirements;

        Recipe(ResourceLocation id, RecipeDraft draft, List<ModuleRequirement> moduleRequirements) {
            super(id, draft);
            this.moduleRequirements = List.copyOf(moduleRequirements);
        }

        public List<ModuleRequirement> getModuleRequirements() {
            return moduleRequirements;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return definition().recipe().serializer();
        }

        @Override
        public RecipeType<?> getType() {
            return definition().recipe().type();
        }
    }
}
