package com.murthinext.ae2pr.api.machine.multiblock;

import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.MenuHandle;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.upgrade.UpgradeKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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

    public static final int BASE_UPGRADE_SLOTS = 1;
    public static final int UPGRADE_SLOTS = 4;

    private record DisabledData(@Nullable Supplier<Component> description) {}

    private final ControllerFactory<E> controllerFactory;
    private final Supplier<Block.Properties> properties;
    private final Supplier<? extends AbstractStructureFacade> structure;
    private final List<MultiblockBonus> bonuses;

    private final List<MultiblockMode> modes;

    @Nullable
    private final RecipeSpec.Binding recipe;

    private final Map<MultiblockMode, RecipeSpec.Binding> modeRecipes;
    private final Set<UpgradeKind> disabledUpgrades;
    private final boolean upgradesTab;
    private final Map<DataStat, DisabledData> disabledData;

    private Consumer<E> clientTicker = controller -> {};

    private MultiblockMachineDefinition(
            String id,
            Class<E> entityClass,
            ControllerFactory<E> controllerFactory,
            Supplier<Block.Properties> properties,
            Supplier<? extends AbstractStructureFacade> structure,
            List<MultiblockBonus> bonuses,
            @Nullable RecipeSpec recipeSpec,
            List<MultiblockMode> modes,
            Function<MultiblockMachineDefinition<E>, MenuHandle<E, ?>> menuFactory,
            Set<UpgradeKind> disabledUpgrades,
            boolean upgradesTab,
            Map<DataStat, DisabledData> disabledData) {
        super(id, id, entityClass, definition -> menuFactory.apply((MultiblockMachineDefinition<E>) definition));
        this.controllerFactory = controllerFactory;
        this.properties = properties;
        this.structure = structure;
        this.bonuses = List.copyOf(bonuses);
        this.modes = modes;
        this.disabledUpgrades = Set.copyOf(disabledUpgrades);
        this.upgradesTab = upgradesTab;
        this.disabledData =
                disabledData.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(disabledData));
        this.recipe = recipeSpec == null ? null : recipeSpec.register(id);
        Map<MultiblockMode, RecipeSpec.Binding> registeredModeRecipes = new HashMap<>();
        for (MultiblockMode mode : modes) {
            RecipeSpec modeRecipe = mode.recipe();
            if (modeRecipe == null) {
                continue;
            }
            registeredModeRecipes.put(mode, modeRecipe.register(id + "_" + mode.id()));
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

    public List<MultiblockMode> modes() {
        return modes;
    }

    public List<MultiblockBonus> bonuses() {
        return bonuses;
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

    private RecipeSpec.Binding requireModeRecipe(MultiblockMode mode) {
        RecipeSpec.Binding registered = modeRecipes.get(mode);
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

    public boolean hasUpgradesTab() {
        return upgradesTab;
    }

    public Set<UpgradeKind> disabledUpgrades() {
        return disabledUpgrades;
    }

    public boolean isUpgradeDisabled(UpgradeKind kind) {
        return disabledUpgrades.contains(kind);
    }

    public boolean isDataDisabled(DataStat stat) {
        return disabledData.containsKey(stat);
    }

    public boolean isAllDataDisabled() {
        return disabledData.size() == DataStat.values().length;
    }

    @Nullable
    public Component disabledDataDescription(DataStat stat) {
        DisabledData entry = disabledData.get(stat);
        if (entry == null || entry.description() == null) {
            return null;
        }
        return entry.description().get();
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
        private final List<MultiblockBonus> bonuses = new ArrayList<>();
        private List<MultiblockMode> modes = List.of();
        private RecipeSpec recipe;
        private Function<MultiblockMachineDefinition<E>, MenuHandle<E, ?>> menu =
                MultiblockMachineDefinition::defaultMenu;
        private final Set<UpgradeKind> disabledUpgrades = new LinkedHashSet<>();
        private boolean upgradesTab = true;
        private final Map<DataStat, DisabledData> disabledData = new EnumMap<>(DataStat.class);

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

        public Builder<E> bonus(MultiblockBonus... bonuses) {
            for (MultiblockBonus bonus : bonuses) {
                this.bonuses.add(Objects.requireNonNull(bonus, "bonus"));
            }
            return this;
        }

        public <T extends Enum<T> & MultiblockMode> Builder<E> modes(Class<T> modeType) {
            List<MultiblockMode> values = List.of(modeType.getEnumConstants());
            if (values.isEmpty()) {
                throw new IllegalArgumentException("Machine must have at least one mode: " + id);
            }
            this.modes = values;
            return this;
        }

        public Builder<E> recipe(RecipeSpec recipe) {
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

        public Builder<E> disableUpgrades(UpgradeKind... kinds) {
            for (UpgradeKind kind : kinds) {
                this.disabledUpgrades.add(Objects.requireNonNull(kind, "kind"));
            }
            return this;
        }

        public Builder<E> disableUpgrades() {
            this.disabledUpgrades.addAll(UpgradeKind.values());
            return this;
        }

        public Builder<E> disableUpgradesTab() {
            disableUpgrades();
            this.upgradesTab = false;
            return this;
        }

        public Builder<E> disableData(DataStat stat) {
            this.disabledData.put(Objects.requireNonNull(stat, "stat"), new DisabledData(null));
            return this;
        }

        public Builder<E> disableData(DataStat stat, String descriptionKey) {
            Objects.requireNonNull(descriptionKey, "descriptionKey");
            this.disabledData.put(
                    Objects.requireNonNull(stat, "stat"),
                    new DisabledData(() -> Component.translatable(descriptionKey)));
            return this;
        }

        public Builder<E> disableData(DataStat stat, Component description) {
            Objects.requireNonNull(description, "description");
            this.disabledData.put(Objects.requireNonNull(stat, "stat"), new DisabledData(() -> description));
            return this;
        }

        public Builder<E> disableData() {
            for (DataStat stat : DataStat.values()) {
                disableData(stat);
            }
            return this;
        }

        public Builder<E> disableData(String descriptionKey) {
            Objects.requireNonNull(descriptionKey, "descriptionKey");
            for (DataStat stat : DataStat.values()) {
                disableData(stat, descriptionKey);
            }
            return this;
        }

        public MultiblockMachineDefinition<E> register() {
            return new MultiblockMachineDefinition<>(
                    id,
                    entityClass,
                    Objects.requireNonNull(controller, () -> "Missing controller: " + id),
                    Objects.requireNonNull(properties, () -> "Missing properties: " + id),
                    Objects.requireNonNull(structure, () -> "Missing structure: " + id),
                    bonuses,
                    recipe,
                    modes,
                    menu,
                    disabledUpgrades,
                    upgradesTab,
                    disabledData);
        }
    }
}
