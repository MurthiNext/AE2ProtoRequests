package com.murthinext.ae2pr.block.machine_part;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEKey;
import appeng.parts.p2p.MEP2PTunnelPart;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelStatus;
import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class MEDataLinkHatchBlockEntity extends BlockEntity implements MachinePart, MachinePart.DataLinkPart {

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

    @Nullable
    private ControllerHost boundController;

    @Nullable
    private NetworkPart boundHostNetwork;

    private final NetworkPart slaveProxy = new SlaveNetworkProxy();

    public MEDataLinkHatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ME_DATA_LINK_HATCH.get(), pos, state);
    }

    public Direction getFacing() {
        return getBlockState().getValue(MachinePartBlock.FACING);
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
    public void detach() {
        boundController = null;
        boundHostNetwork = null;
    }

    @Override
    public void bindController(ControllerHost controller, @Nullable NetworkPart hostNetwork) {
        boundController = controller;
        boundHostNetwork = controller.isDataLinkHost() ? hostNetwork : null;
    }

    @Override
    public void unbindController(ControllerHost controller) {
        if (boundController == controller) {
            boundController = null;
            boundHostNetwork = null;
        }
    }

    @Override
    public NetworkPart asSlaveNetworkPart() {
        return slaveProxy;
    }

    @Override
    public List<ControllerHost> discoverLinkedControllers(ControllerHost host) {
        if (level == null || level.isClientSide || isRemoved() || boundController != host || !host.isDataLinkHost()) {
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
            ControllerHost slave = peer.activeSlaveController();
            return slave != null && slave != host ? List.of(slave) : List.of();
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
                    ControllerHost slave = peer.activeSlaveController();
                    if (slave != null && slave != host) {
                        found.add(slave);
                    }
                }
                return found.isEmpty() ? List.of() : List.copyOf(found);
            }
        }
        return List.of();
    }

    public JadeInfo jadeInfo() {
        ControllerHost controller = boundController;
        if (level == null
                || level.isClientSide
                || controller == null
                || controller.isControllerRemoved()
                || !controller.isFormed()) {
            return new JadeInfo(Role.UNFORMED, 0, null);
        }
        if (controller.isDataLinkHost()) {
            return new JadeInfo(
                    Role.TERMINAL, discoverLinkedControllers(controller).size(), null);
        }
        TerminalLink link = resolveTerminalLink();
        GlobalPos terminalPos = link != null ? link.terminalHatch().controllerGlobalPos() : null;
        return new JadeInfo(Role.MACHINE, 0, terminalPos);
    }

    @Nullable
    private GlobalPos controllerGlobalPos() {
        if (level == null || boundController == null) {
            return null;
        }
        return GlobalPos.of(level.dimension(), boundController.getControllerPos());
    }

    @Nullable
    private ControllerHost activeSlaveController() {
        ControllerHost controller = boundController;
        if (controller == null
                || controller.isDataLinkHost()
                || controller.isControllerRemoved()
                || !controller.isFormed()) {
            return null;
        }
        return controller;
    }

    @Nullable
    private TerminalLink asTerminalLink() {
        ControllerHost controller = boundController;
        if (controller == null
                || !controller.isDataLinkHost()
                || controller.isControllerRemoved()
                || !controller.isFormed()) {
            return null;
        }
        NetworkPart network = boundHostNetwork;
        if (network != null && network.isHatchRemoved()) {
            network = null;
        }
        return new TerminalLink(this, controller, network);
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
    public void onChunkUnloaded() {
        detach();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        detach();
        super.setRemoved();
    }

    private final class SlaveNetworkProxy implements NetworkPart {

        @Override
        public void updateController(ControllerHost controller) {
            if (boundController != null
                    && boundController != controller
                    && !boundController.isControllerRemoved()
                    && boundController.isFormed()) {
                return;
            }
            boundController = controller;
            boundHostNetwork = null;
        }

        @Override
        public void detachController(ControllerHost controller) {
            unbindController(controller);
        }

        @Override
        public ChannelStatus getChannelStatus(ControllerHost controller) {
            if (boundController != controller || isRemoved()) {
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
            if (boundController != controller || isRemoved()) {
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
        public double extractAEPower(double amount, boolean simulate) {
            ControllerHost slave = boundController;
            if (slave == null || !isNetworkConnected(slave)) {
                return 0;
            }
            TerminalLink link = resolveTerminalLink();
            return link != null && link.terminalNetwork() != null
                    ? link.terminalNetwork().extractAEPower(amount, simulate)
                    : 0;
        }

        @Override
        public double getAvailableAEPower() {
            ControllerHost slave = boundController;
            if (slave == null || !isNetworkConnected(slave)) {
                return 0;
            }
            TerminalLink link = resolveTerminalLink();
            return link != null && link.terminalNetwork() != null
                    ? link.terminalNetwork().getAvailableAEPower()
                    : 0;
        }

        @Override
        public long insertProduct(AEKey key, long amount) {
            ControllerHost slave = boundController;
            if (slave == null || !isNetworkConnected(slave)) {
                return 0;
            }
            TerminalLink link = resolveTerminalLink();
            return link != null && link.terminalNetwork() != null
                    ? link.terminalNetwork().insertProduct(key, amount)
                    : 0;
        }

        @Override
        public boolean isHatchRemoved() {
            return isRemoved();
        }
    }
}
