package com.murthinext.ae2pr.api.machine.multiblock;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.MenuHandle;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeSerializer;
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

    private final List<MultiblockMode> modes;

    @Nullable
    private final RecipeSpec.Binding<?> recipe;

    private final Map<MultiblockMode, RecipeSpec.Binding<?>> modeRecipes;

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
            List<MultiblockMode> modes,
            Function<MultiblockMachineDefinition<E>, MenuHandle<E, ?>> menuFactory,
            @Nullable CoreLight coreLight,
            int speedUpgrades) {
        super(
                id,
                id,
                entityClass,
                definition -> menuFactory.apply((MultiblockMachineDefinition<E>) definition),
                speedUpgrades);
        this.controllerFactory = controllerFactory;
        this.properties = properties;
        this.structure = structure;
        this.parallel = parallel;
        this.parallelPerRepeatSlice = parallelPerRepeatSlice;
        this.modeType = modeType;
        this.modes = modes;
        this.coreLight = coreLight;
        this.recipe = recipeSpec == null ? null : recipeSpec.register(id);
        Map<MultiblockMode, RecipeSpec.Binding<?>> registeredModeRecipes = new HashMap<>();
        for (MultiblockMode mode : modes) {
            RecipeSpec<?> modeRecipe = mode.recipe();
            if (modeRecipe == null) {
                continue;
            }
            RecipeSpec.Binding<?> registered = modeRecipe.register(id + "_" + mode.id());
            registeredModeRecipes.put(mode, registered);
            ModeRecipes.bind(mode, registered::type);
        }
        this.modeRecipes = Map.copyOf(registeredModeRecipes);
    }

    public static Builder<AbstractMultiblockControllerBlockEntity> builder(String id) {
        return new Builder<>(id, AbstractMultiblockControllerBlockEntity.class).controller(DefaultController::new);
    }

    public static <E extends AbstractMultiblockControllerBlockEntity> Builder<E> builder(
            String id, Class<E> entityClass) {
        return new Builder<>(id, entityClass);
    }

    private static <E extends AbstractMultiblockControllerBlockEntity> MenuHandle<E, DefaultMenu<E>> defaultMenu(
            MultiblockMachineDefinition<E> definition) {
        return MenuHandle.register(
                definition,
                () -> IForgeMenuType.create(
                        (menuId, inventory, buffer) -> new DefaultMenu<>(definition, menuId, inventory, buffer)),
                (def, menuId, inventory, controller) ->
                        new DefaultMenu<>((MultiblockMachineDefinition<E>) def, menuId, inventory, controller));
    }

    @Override
    protected MultiblockControllerBlock<E> createBlock() {
        return new MultiblockControllerBlock<>(this, properties.get());
    }

    @Override
    @SuppressWarnings("unchecked")
    public MultiblockControllerBlock<E> block() {
        return (MultiblockControllerBlock<E>) super.block();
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

    public List<MultiblockMode> modes() {
        return modes;
    }

    @SuppressWarnings("unchecked") // modeType 由 Builder.modes 约束
    <T extends Enum<T> & MultiblockMode> Class<T> modeType() {
        if (modeType == null) {
            throw new IllegalStateException("Machine has no modes: " + id());
        }
        return (Class<T>) modeType;
    }

    public int parallelPerRepeatSlice() {
        return parallelPerRepeatSlice.getAsInt();
    }

    public boolean hasRecipe() {
        return recipe != null || !modes.isEmpty();
    }

    public RecipeType<?> recipeType() {
        if (recipe != null) {
            return recipe.type();
        }
        if (!modes.isEmpty()) {
            return modes.get(0).recipeType();
        }
        throw new IllegalStateException("Machine has no recipe: " + id());
    }

    public RecipeType<?> recipeType(MultiblockMode mode) {
        return requireModeRecipe(mode).type();
    }

    public RecipeSerializer<?> recipeSerializer() {
        if (recipe == null) {
            throw new IllegalStateException("Machine has no recipe: " + id());
        }
        return recipe.serializer();
    }

    public RecipeSerializer<?> recipeSerializer(MultiblockMode mode) {
        return requireModeRecipe(mode).serializer();
    }

    private RecipeSpec.Binding<?> requireModeRecipe(MultiblockMode mode) {
        RecipeSpec.Binding<?> registered = modeRecipes.get(mode);
        if (registered == null) {
            throw new IllegalStateException("Mode has no recipe: " + id() + "/" + mode.id());
        }
        return registered;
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

    @FunctionalInterface
    public interface MenuFactory<
            E extends AbstractMultiblockControllerBlockEntity, M extends AbstractMultiblockControllerMenu<E>> {
        M create(MultiblockMachineDefinition<E> definition, int id, Inventory inventory, @Nullable E controller);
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
        private List<MultiblockMode> modes = List.of();
        private RecipeSpec<?> recipe;
        private Function<MultiblockMachineDefinition<E>, MenuHandle<E, ?>> menu =
                MultiblockMachineDefinition::defaultMenu;
        private CoreLight coreLight;
        private int speedUpgrades = 4;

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

        public <T extends Enum<T> & MultiblockMode> Builder<E> modes(Class<T> modeType) {
            List<MultiblockMode> values = List.of(modeType.getEnumConstants());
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
                Supplier<MenuType<M>> type, MenuFactory<E, M> factory) {
            this.menu = definition -> MenuHandle.register(
                    definition,
                    type,
                    (def, menuId, inventory, controller) ->
                            factory.create((MultiblockMachineDefinition<E>) def, menuId, inventory, controller));
            return this;
        }

        public Builder<E> coreLight(CoreLight coreLight) {
            this.coreLight = coreLight;
            return this;
        }

        public Builder<E> speedUpgrades(int speedUpgrades) {
            this.speedUpgrades = Math.max(0, speedUpgrades);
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
                    coreLight,
                    speedUpgrades);
        }
    }
}
