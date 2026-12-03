package com.murthinext.ae2pr.api.machine;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerMenu;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.extensions.IForgeMenuType;
import org.jetbrains.annotations.Nullable;

public final class MultiblockMachineDefinition<E extends AbstractMultiblockControllerBlockEntity>
        extends MachineDefinition<E> {

    private final ControllerFactory<E> controllerFactory;
    private final Supplier<Block.Properties> properties;
    private final Supplier<? extends AbstractStructureFacade> structure;
    private final IntSupplier parallel;
    private final IntSupplier parallelPerRepeatSlice;

    @Nullable
    private final Class<? extends Enum<?>> modeType;

    @Nullable
    private final RecipeDefinition<?> recipe;

    private final Map<Mode, RecipeDefinition<?>> modeRecipes;

    @Nullable
    private final CoreLight coreLight;

    private Consumer<E> clientTicker = controller -> {};

    private MultiblockMachineDefinition(
            String id,
            Class<E> entityClass,
            ControllerFactory<E> controllerFactory,
            Supplier<Block.Properties> properties,
            Supplier<? extends AbstractStructureFacade> structure,
            IntSupplier parallel,
            IntSupplier parallelPerRepeatSlice,
            @Nullable Class<? extends Enum<?>> modeType,
            @Nullable RecipeSpec<?> recipeSpec,
            List<Mode> modes,
            Function<MachineDefinition<E>, MenuHandle<E, ?>> menuFactory,
            @Nullable CoreLight coreLight) {
        super(id, id, entityClass, menuFactory, 4, modes);
        this.controllerFactory = controllerFactory;
        this.properties = properties;
        this.structure = structure;
        this.parallel = parallel;
        this.parallelPerRepeatSlice = parallelPerRepeatSlice;
        this.modeType = modeType;
        this.coreLight = coreLight;
        this.recipe = recipeSpec == null ? null : recipeSpec.declare(id);
        Map<Mode, RecipeDefinition<?>> modeRecipes = new HashMap<>();
        for (Mode mode : modes) {
            RecipeSpec<?> modeRecipe = mode.recipe();
            if (modeRecipe == null) {
                continue;
            }
            RecipeDefinition<?> definition = modeRecipe.declare(id + "_" + mode.id());
            modeRecipes.put(mode, definition);
            MachineRecipeTypes.bind(mode, definition);
        }
        this.modeRecipes = Map.copyOf(modeRecipes);
    }

    public static <E extends AbstractMultiblockControllerBlockEntity> Builder<E> builder(
            String id, Class<E> entityClass) {
        return new Builder<>(id, entityClass);
    }

    private static <E extends AbstractMultiblockControllerBlockEntity> MenuHandle<E, MachineMenu<E>> defaultMenu(
            MachineDefinition<E> definition) {
        return MenuHandle.register(
                definition,
                () -> IForgeMenuType.create(
                        (menuId, inventory, buffer) -> new MachineMenu<>(definition, menuId, inventory, buffer)),
                MachineMenu::new);
    }

    @Override
    protected MachineBlock<E> createBlock() {
        return new MachineBlock<>(this, properties.get());
    }

    @Override
    protected E createBlockEntity(BlockPos pos, BlockState state) {
        return controllerFactory.create(this, pos, state);
    }

    public AbstractStructureFacade structure() {
        return structure.get();
    }

    public int maxParallel() {
        return parallel.getAsInt();
    }

    @SuppressWarnings("unchecked") // modeType 由 Builder.modes 约束
    <T extends Enum<T> & Mode> Class<T> modeType() {
        if (modeType == null) {
            throw new IllegalStateException("Machine has no modes: " + id());
        }
        return (Class<T>) modeType;
    }

    public int parallelPerRepeatSlice() {
        return parallelPerRepeatSlice.getAsInt();
    }

    @Nullable
    public RecipeDefinition<?> recipe() {
        return recipe;
    }

    public RecipeDefinition<?> recipe(Mode mode) {
        RecipeDefinition<?> modeRecipe = modeRecipes.get(mode);
        if (modeRecipe == null) {
            throw new IllegalStateException("Mode has no recipe: " + id() + "/" + mode.id());
        }
        return modeRecipe;
    }

    public RecipeType<?> recipeType() {
        if (recipe != null) {
            return recipe.type();
        }
        if (!modes().isEmpty()) {
            return modes().get(0).recipeType();
        }
        throw new IllegalStateException("Machine has no recipe: " + id());
    }

    public void clientTicker(Consumer<E> ticker) {
        clientTicker = ticker;
    }

    void clientTick(E controller) {
        clientTicker.accept(controller);
    }

    @Nullable
    public CoreLight coreLight() {
        return coreLight;
    }

    @FunctionalInterface
    public interface ControllerFactory<E extends AbstractMultiblockControllerBlockEntity> {
        E create(MultiblockMachineDefinition<E> definition, BlockPos pos, BlockState state);
    }

    public static final class Builder<E extends AbstractMultiblockControllerBlockEntity> {

        private final String id;
        private final Class<E> entityClass;
        private ControllerFactory<E> controller;
        private Supplier<Block.Properties> properties;
        private Supplier<? extends AbstractStructureFacade> structure;
        private IntSupplier parallel;
        private IntSupplier parallelPerRepeatSlice = () -> 0;
        private Class<? extends Enum<?>> modeType;
        private List<Mode> modes = List.of();
        private RecipeSpec<?> recipe;
        private Function<MachineDefinition<E>, MenuHandle<E, ?>> menu = MultiblockMachineDefinition::defaultMenu;
        private CoreLight coreLight;

        private Builder(String id, Class<E> entityClass) {
            this.id = id;
            this.entityClass = entityClass;
        }

        public Builder<E> controller(ControllerFactory<E> controller) {
            this.controller = controller;
            return this;
        }

        public Builder<E> properties(Supplier<Block.Properties> properties) {
            this.properties = properties;
            return this;
        }

        public Builder<E> structure(Supplier<? extends AbstractStructureFacade> structure) {
            this.structure = structure;
            return this;
        }

        public Builder<E> parallel(IntSupplier parallel) {
            this.parallel = parallel;
            return this;
        }

        public Builder<E> parallelPerRepeatSlice(IntSupplier parallelPerRepeatSlice) {
            this.parallelPerRepeatSlice = parallelPerRepeatSlice;
            return this;
        }

        public <T extends Enum<T> & Mode> Builder<E> modes(Class<T> modeType) {
            List<Mode> values = List.of(modeType.getEnumConstants());
            if (values.isEmpty()) {
                throw new IllegalArgumentException("Machine must have at least one mode: " + id);
            }
            this.modeType = modeType;
            this.modes = values;
            return this;
        }

        public Builder<E> recipe(RecipeSpec<?> recipe) {
            this.recipe = recipe;
            return this;
        }

        public <M extends AbstractMultiblockControllerMenu<E>> Builder<E> menu(
                Supplier<MenuType<M>> type, MenuHandle.MenuFactory<E, M> factory) {
            this.menu = definition -> MenuHandle.register(definition, type, factory);
            return this;
        }

        public Builder<E> coreLight(CoreLight coreLight) {
            this.coreLight = coreLight;
            return this;
        }

        public MultiblockMachineDefinition<E> register() {
            return new MultiblockMachineDefinition<>(
                    id,
                    entityClass,
                    Objects.requireNonNull(controller, () -> "Missing controller: " + id),
                    Objects.requireNonNull(properties, () -> "Missing properties: " + id),
                    Objects.requireNonNull(structure, () -> "Missing structure: " + id),
                    Objects.requireNonNull(parallel, () -> "Missing parallel: " + id),
                    parallelPerRepeatSlice,
                    modeType,
                    recipe,
                    modes,
                    menu,
                    coreLight);
        }
    }
}
