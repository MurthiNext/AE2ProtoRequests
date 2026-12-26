package com.murthinext.ae2pr.device.quantum_interface;

import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import appeng.capabilities.Capabilities;
import appeng.items.parts.PartModels;
import appeng.me.helpers.MachineSource;
import appeng.parts.AEBasePart;
import appeng.parts.PartModel;
import com.murthinext.ae2pr.api.Ids;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

public class QuantumEntanglementInterfacePart extends AEBasePart {

    @PartModels
    public static final ResourceLocation MODEL_BASE = Ids.of("part/quantum_entanglement_interface");

    private static final IPartModel MODELS = new PartModel(MODEL_BASE);

    private final IActionSource actionSource = new MachineSource(this);
    private final NetworkSink sink = new NetworkSink(this::getMainNode, actionSource, this::getName);
    private final LazyOptional<MEStorage> storageCapability = LazyOptional.of(() -> sink);
    private final LazyOptional<GenericInternalInventory> genericCapability = LazyOptional.of(() -> sink);

    public QuantumEntanglementInterfacePart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(1);
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        bch.addBox(2, 2, 14, 14, 14, 16);
        bch.addBox(5, 5, 12, 11, 11, 14);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 4;
    }

    @Override
    public IPartModel getStaticModels() {
        return MODELS;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capabilityClass) {
        if (capabilityClass == Capabilities.STORAGE) {
            return storageCapability.cast();
        }
        if (capabilityClass == Capabilities.GENERIC_INTERNAL_INV) {
            return genericCapability.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public void removeFromWorld() {
        super.removeFromWorld();
        storageCapability.invalidate();
        genericCapability.invalidate();
    }
}
