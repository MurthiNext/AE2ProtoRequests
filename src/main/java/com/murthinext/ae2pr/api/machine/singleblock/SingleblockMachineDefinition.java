package com.murthinext.ae2pr.api.machine.singleblock;

import appeng.block.AEBaseBlockItem;
import appeng.blockentity.AEBaseBlockEntity;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.MenuHandle;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class SingleblockMachineDefinition<E extends AbstractSingleblockMachineBlockEntity>
        extends MachineDefinition<E> {

    private final Supplier<Block.Properties> blockProperties;
    private final Function<SingleblockMachineDefinition<E>, AbstractSingleblockMachineBlock<E>> blockFactory;
    private final EntityFactory<E> entityFactory;
    private final int upgradeSlots;
    private final int slots;
    private final DoubleSupplier powerCapacity;

    private SingleblockMachineDefinition(
            String id,
            Class<E> entityClass,
            Supplier<Block.Properties> blockProperties,
            Function<SingleblockMachineDefinition<E>, AbstractSingleblockMachineBlock<E>> blockFactory,
            EntityFactory<E> entityFactory,
            Function<MachineDefinition<E>, MenuHandle<E, ?>> menuFactory,
            int upgradeSlots,
            int slots,
            DoubleSupplier powerCapacity) {
        super(id, id, entityClass, menuFactory);
        this.blockProperties = blockProperties;
        this.blockFactory = blockFactory;
        this.entityFactory = entityFactory;
        this.upgradeSlots = Math.max(0, upgradeSlots);
        this.slots = slots;
        this.powerCapacity = powerCapacity;
    }

    public static <E extends AbstractSingleblockMachineBlockEntity, M extends AbstractSingleblockMachineMenu<E>>
            SingleblockMachineDefinition<E> create(
                    String id,
                    Class<E> entityClass,
                    Supplier<Block.Properties> blockProperties,
                    EntityFactory<E> entityFactory,
                    Supplier<MenuType<M>> menuTypeFactory,
                    MenuHandle.MenuFactory<E, M> menuFactory,
                    int upgradeSlots,
                    int slots,
                    DoubleSupplier powerCapacity) {
        return create(
                id,
                entityClass,
                blockProperties,
                DefaultBlock::new,
                entityFactory,
                menuTypeFactory,
                menuFactory,
                upgradeSlots,
                slots,
                powerCapacity);
    }

    public static <E extends AbstractSingleblockMachineBlockEntity, M extends AbstractSingleblockMachineMenu<E>>
            SingleblockMachineDefinition<E> create(
                    String id,
                    Class<E> entityClass,
                    Supplier<Block.Properties> blockProperties,
                    Function<SingleblockMachineDefinition<E>, AbstractSingleblockMachineBlock<E>> blockFactory,
                    EntityFactory<E> entityFactory,
                    Supplier<MenuType<M>> menuTypeFactory,
                    MenuHandle.MenuFactory<E, M> menuFactory,
                    int upgradeSlots,
                    int slots,
                    DoubleSupplier powerCapacity) {
        return new SingleblockMachineDefinition<>(
                id,
                entityClass,
                blockProperties,
                blockFactory,
                entityFactory,
                definition -> MenuHandle.register(definition, menuTypeFactory, menuFactory),
                upgradeSlots,
                slots,
                powerCapacity);
    }

    public Block.Properties properties() {
        return blockProperties.get();
    }

    public int upgradeSlots() {
        return upgradeSlots;
    }

    public int slots() {
        return slots;
    }

    public double powerCapacity() {
        return powerCapacity.getAsDouble();
    }

    public void bindBlockEntity() {
        BlockEntityType<E> type = blockEntityType();
        block().setBlockEntity(entityClass(), type, null, (level, pos, state, machine) -> machine.serverTick());
        AEBaseBlockEntity.registerBlockEntityItem(type, item());
    }

    @Override
    protected AbstractSingleblockMachineBlock<E> createBlock() {
        return blockFactory.apply(this);
    }

    @Override
    protected BlockItem createItem() {
        return new AEBaseBlockItem(block(), new Item.Properties());
    }

    @Override
    protected E createBlockEntity(BlockPos pos, BlockState state) {
        return entityFactory.create(this, pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public AbstractSingleblockMachineBlock<E> block() {
        return (AbstractSingleblockMachineBlock<E>) super.block();
    }

    @FunctionalInterface
    public interface EntityFactory<E extends AbstractSingleblockMachineBlockEntity> {
        E create(SingleblockMachineDefinition<E> definition, BlockPos pos, BlockState state);
    }

    private static final class DefaultBlock<E extends AbstractSingleblockMachineBlockEntity>
            extends AbstractSingleblockMachineBlock<E> {

        private DefaultBlock(SingleblockMachineDefinition<E> definition) {
            super(definition);
        }
    }
}
