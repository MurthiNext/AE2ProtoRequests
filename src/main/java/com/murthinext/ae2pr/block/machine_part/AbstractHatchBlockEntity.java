package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchBindings;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchPart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class AbstractHatchBlockEntity<V> extends BlockEntity implements HatchPart {

    protected final HatchBindings<V> bindings = new HatchBindings<>();

    protected AbstractHatchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean canAttachController(ControllerHost controller) {
        return bindings.canAttach(controller, sharePolicy());
    }

    @Override
    public void attachController(ControllerHost controller) {
        if (bindings.attach(controller, sharePolicy())) {
            onBindingsChanged();
        }
    }

    @Override
    public void detachController(ControllerHost controller) {
        if (bindings.detach(controller)) {
            onBindingsChanged();
        }
    }

    protected HatchBindings<V> bindings() {
        return bindings;
    }

    protected void onBindingsChanged() {}
}
