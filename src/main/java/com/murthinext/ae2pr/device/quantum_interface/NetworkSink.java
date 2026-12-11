package com.murthinext.ae2pr.device.quantum_interface;

import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * 无缓存的网络存储汇：写入直接转交给所连 ME 网络，网络无法完整接收时整批拒绝。
 */
public final class NetworkSink implements MEStorage, GenericInternalInventory {

    private final Supplier<IManagedGridNode> node;
    private final IActionSource actionSource;
    private final Supplier<Component> description;

    public NetworkSink(
            Supplier<IManagedGridNode> node, IActionSource actionSource, Supplier<Component> description) {
        this.node = node;
        this.actionSource = actionSource;
        this.description = description;
    }

    public long insertIntoNetwork(AEKey key, long amount, Actionable mode) {
        if (key == null || amount <= 0) {
            return 0;
        }
        var managedNode = node.get();
        if (managedNode == null || !managedNode.isActive()) {
            return 0;
        }
        var grid = managedNode.getGrid();
        if (grid == null) {
            return 0;
        }
        var storage = grid.getStorageService().getInventory();
        if (mode == Actionable.SIMULATE) {
            return storage.insert(key, amount, Actionable.SIMULATE, actionSource);
        }
        // 先模拟整批，网络无法完整接收时不做任何写入，交由物流保留原物
        long accepted = storage.insert(key, amount, Actionable.SIMULATE, actionSource);
        if (accepted < amount) {
            return 0;
        }
        return storage.insert(key, amount, Actionable.MODULATE, actionSource);
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return insertIntoNetwork(what, amount, mode);
    }

    @Override
    public Component getDescription() {
        var text = description.get();
        return text != null ? text : Component.empty();
    }

    @Override
    public int size() {
        return 1;
    }

    @Nullable
    @Override
    public GenericStack getStack(int slot) {
        return null;
    }

    @Nullable
    @Override
    public AEKey getKey(int slot) {
        return null;
    }

    @Override
    public long getAmount(int slot) {
        return 0;
    }

    @Override
    public long getMaxAmount(AEKey key) {
        return Long.MAX_VALUE;
    }

    @Override
    public long getCapacity(AEKeyType keyType) {
        return Long.MAX_VALUE;
    }

    @Override
    public boolean canInsert() {
        return true;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public void setStack(int slot, @Nullable GenericStack newStack) {
    }

    @Override
    public boolean isAllowed(AEKey what) {
        return true;
    }

    @Override
    public long insert(int slot, AEKey what, long amount, Actionable mode) {
        return insertIntoNetwork(what, amount, mode);
    }

    @Override
    public long extract(int slot, AEKey what, long amount, Actionable mode) {
        return 0;
    }

    @Override
    public void beginBatch() {
    }

    @Override
    public void endBatch() {
    }

    @Override
    public void endBatchSuppressed() {
    }

    @Override
    public void onChange() {
    }
}
