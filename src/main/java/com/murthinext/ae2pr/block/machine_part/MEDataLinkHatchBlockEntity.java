package com.murthinext.ae2pr.block.machine_part;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEKey;
import appeng.parts.p2p.MEP2PTunnelPart;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelStatus;
import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart.NetworkPart;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class MEDataLinkHatchBlockEntity extends AbstractAdvancedHatchBlockEntity<NetworkPart>
        implements MachinePart.DataLinkPart {

    private static final String SYNC_CONTROLLER_ID = "sharedController";

    public enum Role {
        UNFORMED,
        TERMINAL,
        MACHINE
    }

    public record JadeInfo(
            Role role, int linkedCount, @Nullable GlobalPos terminalPos) {}

    private record TerminalLink(
            MEDataLinkHatchBlockEntity terminalHatch,
            ControllerHost terminalHost,
            @Nullable NetworkPart terminalNetwork) {}

    private final NetworkPart slaveProxy = new SlaveNetworkProxy();

    @Nullable
    private BlockPos syncedControllerPos;

    public MEDataLinkHatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ME_DATA_LINK_HATCH.get(), pos, state);
    }

    public Direction getFacing() {
        return getBlockState().getValue(AbstractHatchBlock.FACING);
    }

    @Override
    public BlockPos getPartPos() {
        return worldPosition;
    }

    @Nullable
    @Override
    public ItemPart items() {
        return null;
    }

    @Nullable
    @Override
    public FluidPart fluids() {
        return null;
    }

    @Nullable
    @Override
    public NetworkPart network() {
        return null;
    }

    @Override
    public DataLinkPart dataLink() {
        return this;
    }

    @Override
    public boolean isRecipeIsolated() {
        return false;
    }

    @Override
    public boolean canAttachController(ControllerHost controller) {
        if (controller == null) {
            return false;
        }
        if (level != null && level.isClientSide) {
            return syncedControllerPos == null || syncedControllerPos.equals(controller.getControllerPos());
        }
        return super.canAttachController(controller);
    }

    @Override
    public void bindController(ControllerHost controller, @Nullable NetworkPart hostNetwork) {
        if (bindings.put(controller, controller.isDataLinkHost() ? hostNetwork : null, sharePolicy())) {
            onBindingsChanged();
        }
    }

    @Override
    public void unbindController(ControllerHost controller) {
        if (bindings.detach(controller)) {
            onBindingsChanged();
        }
    }

    @Override
    public NetworkPart asSlaveNetworkPart() {
        return slaveProxy;
    }

    @Override
    public List<ControllerHost> discoverLinkedControllers(ControllerHost host) {
        if (level == null || level.isClientSide || isRemoved() || !bindings.contains(host) || !host.isDataLinkHost()) {
            return List.of();
        }
        Direction facing = getFacing();
        BlockPos frontPos = worldPosition.relative(facing);
        if (!level.isLoaded(frontPos)) {
            return List.of();
        }
        BlockEntity frontBe = level.getBlockEntity(frontPos);
        if (frontBe instanceof MEDataLinkHatchBlockEntity peer
                && !peer.isRemoved()
                && peer.getFacing() == facing.getOpposite()) {
            List<ControllerHost> slaves = peer.activeSlaveControllers();
            if (slaves.isEmpty()) {
                return List.of();
            }
            List<ControllerHost> found = new ArrayList<>(slaves.size());
            for (ControllerHost slave : slaves) {
                if (slave != host) {
                    found.add(slave);
                }
            }
            return found.isEmpty() ? List.of() : List.copyOf(found);
        }
        if (frontBe instanceof IPartHost partHost) {
            IPart part = partHost.getPart(facing.getOpposite());
            if (part instanceof MEP2PTunnelPart inputTunnel && isOnlineInputTunnel(inputTunnel)) {
                List<MEP2PTunnelPart> outputs = inputTunnel.getOutputs();
                if (outputs.isEmpty()) {
                    return List.of();
                }
                List<ControllerHost> found = new ArrayList<>(outputs.size());
                for (MEP2PTunnelPart outputTunnel : outputs) {
                    if (!isOnlineOutputTunnel(outputTunnel)) {
                        continue;
                    }
                    MEDataLinkHatchBlockEntity peer = resolveHatchBehindTunnel(outputTunnel);
                    if (peer == null || peer == this) {
                        continue;
                    }
                    for (ControllerHost slave : peer.activeSlaveControllers()) {
                        if (slave != host && !found.contains(slave)) {
                            found.add(slave);
                        }
                    }
                }
                return found.isEmpty() ? List.of() : List.copyOf(found);
            }
        }
        return List.of();
    }

    public JadeInfo jadeInfo() {
        if (level == null || level.isClientSide) {
            return new JadeInfo(Role.UNFORMED, 0, null);
        }
        ControllerHost terminal = firstValidHost(true);
        if (terminal != null) {
            return new JadeInfo(
                    Role.TERMINAL, discoverLinkedControllers(terminal).size(), null);
        }
        ControllerHost machine = firstValidHost(false);
        if (machine == null) {
            return new JadeInfo(Role.UNFORMED, 0, null);
        }
        TerminalLink link = resolveTerminalLink();
        GlobalPos terminalPos = link != null ? link.terminalHatch().controllerGlobalPos() : null;
        return new JadeInfo(Role.MACHINE, 0, terminalPos);
    }

    @Nullable
    private ControllerHost firstValidHost(boolean terminal) {
        for (ControllerHost controller : bindings.hosts()) {
            if (controller.isDataLinkHost() != terminal) {
                continue;
            }
            if (controller.isControllerRemoved() || !controller.isFormed()) {
                continue;
            }
            return controller;
        }
        return null;
    }

    private List<ControllerHost> activeSlaveControllers() {
        List<ControllerHost> slaves = new ArrayList<>();
        for (ControllerHost controller : bindings.hosts()) {
            if (controller.isDataLinkHost() || controller.isControllerRemoved() || !controller.isFormed()) {
                continue;
            }
            slaves.add(controller);
        }
        return slaves;
    }

    @Nullable
    private GlobalPos controllerGlobalPos() {
        if (level == null) {
            return null;
        }
        ControllerHost controller = firstValidHost(true);
        if (controller == null) {
            controller = firstValidHost(false);
        }
        if (controller == null) {
            return null;
        }
        return GlobalPos.of(level.dimension(), controller.getControllerPos());
    }

    @Nullable
    private TerminalLink asTerminalLink() {
        for (ControllerHost controller : bindings.hosts()) {
            if (!controller.isDataLinkHost() || controller.isControllerRemoved() || !controller.isFormed()) {
                continue;
            }
            NetworkPart network = bindings.value(controller);
            if (network != null && network.isHatchRemoved()) {
                network = null;
            }
            return new TerminalLink(this, controller, network);
        }
        return null;
    }

    @Nullable
    private TerminalLink resolveTerminalLink() {
        if (level == null || level.isClientSide || isRemoved()) {
            return null;
        }
        Direction facing = getFacing();
        BlockPos frontPos = worldPosition.relative(facing);
        if (!level.isLoaded(frontPos)) {
            return null;
        }
        BlockEntity frontBe = level.getBlockEntity(frontPos);
        if (frontBe instanceof MEDataLinkHatchBlockEntity peer
                && !peer.isRemoved()
                && peer.getFacing() == facing.getOpposite()) {
            return peer.asTerminalLink();
        }
        if (frontBe instanceof IPartHost partHost) {
            IPart part = partHost.getPart(facing.getOpposite());
            if (part instanceof MEP2PTunnelPart outputTunnel && isOnlineOutputTunnel(outputTunnel)) {
                MEP2PTunnelPart inputTunnel = outputTunnel.getInput();
                if (inputTunnel != null && isOnlineInputTunnel(inputTunnel)) {
                    MEDataLinkHatchBlockEntity peer = resolveHatchBehindTunnel(inputTunnel);
                    if (peer != null && peer != this) {
                        return peer.asTerminalLink();
                    }
                }
            }
        }
        return null;
    }

    private static boolean isOnlineInputTunnel(MEP2PTunnelPart tunnel) {
        return !tunnel.isOutput()
                && tunnel.getFrequency() != 0
                && tunnel.getMainNode().isActive()
                && tunnel.getInput() == tunnel;
    }

    private static boolean isOnlineOutputTunnel(MEP2PTunnelPart tunnel) {
        return tunnel.isOutput()
                && tunnel.getFrequency() != 0
                && tunnel.getMainNode().isActive();
    }

    @Nullable
    private static MEDataLinkHatchBlockEntity resolveHatchBehindTunnel(MEP2PTunnelPart tunnel) {
        BlockEntity hostBe = tunnel.getBlockEntity();
        Direction side = tunnel.getSide();
        if (hostBe == null || side == null) {
            return null;
        }
        Level targetLevel = hostBe.getLevel();
        if (targetLevel == null || targetLevel.isClientSide) {
            return null;
        }
        BlockPos targetPos = hostBe.getBlockPos().relative(side);
        if (!targetLevel.isLoaded(targetPos)) {
            return null;
        }
        if (targetLevel.getBlockEntity(targetPos) instanceof MEDataLinkHatchBlockEntity hatch
                && !hatch.isRemoved()
                && hatch.getFacing() == side.getOpposite()) {
            return hatch;
        }
        return null;
    }

    @Override
    protected void onBindingsChanged() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockPos next = null;
        for (ControllerHost host : bindings.hosts()) {
            if (!host.isControllerRemoved()) {
                next = host.getControllerPos();
                break;
            }
        }
        if (Objects.equals(next, syncedControllerPos)) {
            return;
        }
        syncedControllerPos = next;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        if (syncedControllerPos != null) {
            tag.putLong(SYNC_CONTROLLER_ID, syncedControllerPos.asLong());
        }
        return tag;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            readSyncTag(tag);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readSyncTag(tag);
    }

    private void readSyncTag(CompoundTag tag) {
        syncedControllerPos = tag.contains(SYNC_CONTROLLER_ID) ? BlockPos.of(tag.getLong(SYNC_CONTROLLER_ID)) : null;
    }

    @Override
    public void onChunkUnloaded() {
        bindings.clear();
        syncedControllerPos = null;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        bindings.clear();
        syncedControllerPos = null;
        super.setRemoved();
    }

    private final class SlaveNetworkProxy implements NetworkPart {

        @Override
        public void updateController(ControllerHost controller) {
            if (controller.isControllerRemoved()) {
                return;
            }
            if (bindings.put(controller, null, sharePolicy())) {
                onBindingsChanged();
            }
        }

        @Override
        public void detachController(ControllerHost controller) {
            unbindController(controller);
        }

        @Override
        public ChannelStatus getChannelStatus(ControllerHost controller) {
            if (!bindings.contains(controller) || isRemoved()) {
                return ChannelStatus.NONE;
            }
            TerminalLink link = resolveTerminalLink();
            if (link == null
                    || link.terminalNetwork() == null
                    || link.terminalHost().isWorkPaused()) {
                return ChannelStatus.NONE;
            }
            return link.terminalNetwork().getChannelStatus(controller);
        }

        @Override
        public boolean isNetworkConnected(ControllerHost controller) {
            if (!bindings.contains(controller) || isRemoved()) {
                return false;
            }
            TerminalLink link = resolveTerminalLink();
            if (link == null
                    || link.terminalNetwork() == null
                    || link.terminalHost().isWorkPaused()) {
                return false;
            }
            return link.terminalNetwork().isNetworkConnected(controller);
        }

        @Override
        public double extractAEPower(ControllerHost controller, double amount, boolean simulate) {
            if (!isNetworkConnected(controller)) {
                return 0;
            }
            TerminalLink link = resolveTerminalLink();
            return link != null && link.terminalNetwork() != null
                    ? link.terminalNetwork().extractAEPower(controller, amount, simulate)
                    : 0;
        }

        @Override
        public double getAvailableAEPower(ControllerHost controller) {
            if (!isNetworkConnected(controller)) {
                return 0;
            }
            TerminalLink link = resolveTerminalLink();
            return link != null && link.terminalNetwork() != null
                    ? link.terminalNetwork().getAvailableAEPower(controller)
                    : 0;
        }

        @Override
        public long insertProduct(ControllerHost controller, AEKey key, long amount) {
            if (!isNetworkConnected(controller)) {
                return 0;
            }
            TerminalLink link = resolveTerminalLink();
            return link != null && link.terminalNetwork() != null
                    ? link.terminalNetwork().insertProduct(controller, key, amount)
                    : 0;
        }

        @Override
        public boolean isHatchRemoved() {
            return isRemoved();
        }
    }
}
