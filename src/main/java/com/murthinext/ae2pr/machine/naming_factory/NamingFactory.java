package com.murthinext.ae2pr.machine.naming_factory;

import appeng.blockentity.AEBaseBlockEntity;
import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.network.simple.SimpleChannel;

public final class NamingFactory {

    private static SingleblockMachineDefinition<Controller> definition;

    private NamingFactory() {}

    public static SingleblockMachineDefinition<?> register() {
        definition = SingleblockMachineDefinition.create(
                "naming_factory",
                Controller.class,
                () -> BlockProperties.metal().noOcclusion(),
                FactoryBlock::new,
                Controller::new,
                () -> Menu.TYPE,
                Menu::new,
                4,
                Controller.SLOT_COUNT,
                () -> ExtraConfig.NAMING_FACTORY_MAX_POWER);
        return definition;
    }

    public static SingleblockMachineDefinition<?> definition() {
        return registered();
    }

    public static void bindBlockEntity() {
        SingleblockMachineDefinition<Controller> definition = registered();
        BlockEntityType<Controller> type = definition.blockEntityType();
        definition.block().setBlockEntity(Controller.class, type, null, null);
        AEBaseBlockEntity.registerBlockEntityItem(type, definition.item());
    }

    public static void registerPacket(SimpleChannel channel, int id) {
        channel.registerMessage(
                id, RenamePacket.class, RenamePacket::encode, RenamePacket::decode, RenamePacket::handle);
    }

    static SingleblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Naming factory not registered");
    }
}
