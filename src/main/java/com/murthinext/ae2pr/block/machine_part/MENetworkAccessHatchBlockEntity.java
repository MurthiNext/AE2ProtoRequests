package com.murthinext.ae2pr.block.machine_part;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEKey;
import appeng.blockentity.grid.AENetworkBlockEntity;
import appeng.me.helpers.MachineSource;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelRequest;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelStatus;
import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchBindings;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchPart;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class MENetworkAccessHatchBlockEntity extends AENetworkBlockEntity
        implements HatchPart, MachinePart.NetworkPart {

    private static final int MAX_CHANNELS = 8;

    private static final IGridNodeListener<BlockEntity> CHANNEL_LISTENER = (owner, node) -> owner.setChanged();

    private final List<IManagedGridNode> channelNodes = new ArrayList<>();
    private final Map<ChannelRequest, Claim> claims = new LinkedHashMap<>();
    private final HatchBindings<Void> bindings = new HatchBindings<>();
    private final Map<ControllerHost, ControllerHost> extraHostGates = new LinkedHashMap<>();
    private final MachineSource actionSource =
            new MachineSource(() -> getMainNode().getNode());
    private int requiredChannels;

    public MENetworkAccessHatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ME_NETWORK_ACCESS_HATCH.get(), pos, state);
        getMainNode().setIdlePowerUsage(0);
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.of(getBlockState().getValue(AbstractHatchBlock.FACING));
    }

    public void updateGridConnectableSides() {
        onGridConnectableSidesChanged();
    }

    @Override
    public boolean canAttachController(ControllerHost controller) {
        return bindings.canAttach(controller, sharePolicy());
    }

    @Override
    public void attachController(ControllerHost controller) {
        updateController(controller);
    }

    @Override
    public void updateController(ControllerHost controller) {
        if (controller == null) {
            return;
        }
        bindings.pruneInactive();
        if (controller.isControllerRemoved() || !controller.isFormed()) {
            if (bindings.detach(controller)) {
                updateChannels();
            }
            return;
        }
        bindings.put(controller, null, sharePolicy());
        updateChannels();
    }

    @Override
    public void detachController(ControllerHost controller) {
        if (controller == null) {
            return;
        }
        bindings.detach(controller);
        updateChannels();
    }

    private void updateChannels() {
        if (level == null || level.isClientSide) {
            return;
        }
        bindings.pruneInactive();
        List<ControllerHost> hosts = new ArrayList<>(bindings.hosts());
        hosts.sort(Comparator.comparing(ControllerHost::getControllerPos));
        Map<ControllerHost, List<ChannelRequest.Entry>> extras = new LinkedHashMap<>();
        extraHostGates.clear();
        Map<ChannelRequest, Pending> pending = new LinkedHashMap<>();

        // 所有主机的主频道优先分配，保证共享接入仓的每个主机都能连网
        for (ControllerHost host : hosts) {
            addDemand(pending, host.channelRequest(), host, null);
        }
        for (ControllerHost host : hosts) {
            List<ChannelRequest.Entry> entries = host.extraChannelRequests();
            if (entries.isEmpty()) {
                continue;
            }
            extras.put(host, entries);
            if (host.isWorkPaused()) {
                continue;
            }
            for (ChannelRequest.Entry entry : entries) {
                ControllerHost extraHost = entry.host();
                if (extraHost.isControllerRemoved() || !extraHost.isFormed()) {
                    continue;
                }
                extraHostGates.putIfAbsent(extraHost, host);
                if (entry.request() == extraHost.channelRequest()) {
                    addDemand(pending, entry.request(), extraHost, host);
                }
            }
        }
        for (ControllerHost host : hosts) {
            for (ChannelRequest request : host.partChannelRequests()) {
                addDemand(pending, request, host, null);
            }
        }
        for (Map.Entry<ControllerHost, List<ChannelRequest.Entry>> extra : extras.entrySet()) {
            ControllerHost host = extra.getKey();
            if (host.isWorkPaused()) {
                continue;
            }
            for (ChannelRequest.Entry entry : extra.getValue()) {
                ControllerHost extraHost = entry.host();
                if (extraHost.isControllerRemoved() || !extraHost.isFormed()) {
                    continue;
                }
                if (entry.request() != extraHost.channelRequest()) {
                    addDemand(pending, entry.request(), extraHost, host);
                }
            }
        }

        IGridNode mainNode = getMainNode().getNode();
        List<ChannelRequest> retained = new ArrayList<>(MAX_CHANNELS);
        long required = 0;
        // 同一请求被多个主机共用时只计一次配额，主机、仓室与从属机器共同分享 8 频道池
        for (Pending entry : pending.values()) {
            ChannelRequest request = entry.request;
            int demand = request.demand();
            if (demand <= 0) {
                continue;
            }
            Claim claim = claims.get(request);
            if (claim == null && request.isBound()) {
                continue;
            }
            required += demand;
            if (mainNode == null || required > MAX_CHANNELS) {
                continue;
            }
            if (claim == null) {
                claim = new Claim(request);
                if (!request.tryBind(claim)) {
                    continue;
                }
                claims.put(request, claim);
            }
            claim.setHosts(entry.hosts);
            claim.requiredThrough = (int) required;
            retained.add(request);
        }
        requiredChannels = (int) Math.min(Integer.MAX_VALUE, required);
        claims.entrySet().removeIf(entry -> {
            if (retained.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().close();
            return true;
        });
        if (mainNode != null) {
            resizePool(mainNode, Math.min(MAX_CHANNELS, requiredChannels));
            for (Claim claim : claims.values()) {
                claim.updateServices(mainNode);
            }
        }
    }

    private static void addDemand(
            Map<ChannelRequest, Pending> pending,
            ChannelRequest request,
            ControllerHost host,
            @Nullable ControllerHost gate) {
        Pending entry = pending.computeIfAbsent(request, Pending::new);
        if (!entry.hosts.containsKey(host)) {
            entry.hosts.put(host, gate);
        } else if (gate == null) {
            entry.hosts.put(host, null);
        }
    }

    private IManagedGridNode createInternalNode(BlockEntity owner, IGridNode mainNode) {
        var node = GridHelper.createManagedNode(owner, CHANNEL_LISTENER)
                .setInWorldNode(false)
                .setIdlePowerUsage(0);
        node.setOwningPlayerId(mainNode.getOwningPlayerId());
        return node;
    }

    // 只有接入仓的频道池向 AE2 申请频道。服务节点不另外占频道。
    private void resizePool(IGridNode mainNode, int requested) {
        while (channelNodes.size() > requested) {
            channelNodes.remove(channelNodes.size() - 1).destroy();
        }
        while (channelNodes.size() < requested) {
            IManagedGridNode node = createInternalNode(this, mainNode).setFlags(GridFlags.REQUIRE_CHANNEL);
            channelNodes.add(node);
            node.create(level, worldPosition);
            GridHelper.createConnection(mainNode, node.getNode());
        }
    }

    private int allocatedChannels() {
        IGridNode mainNode = getMainNode().getNode();
        if (mainNode == null || mainNode.getInWorldConnections().isEmpty() || !mainNode.hasGridBooted()) {
            return 0;
        }
        int allocated = 0;
        for (IManagedGridNode node : channelNodes) {
            if (node.getNode() != null && node.getNode().meetsChannelRequirements()) {
                allocated++;
            }
        }
        return allocated;
    }

    @Override
    public ChannelStatus getChannelStatus(ControllerHost target) {
        if (target == null || isRemoved()) {
            return ChannelStatus.NONE;
        }
        boolean direct = bindings.contains(target);
        if (!direct) {
            ControllerHost gate = extraHostGates.get(target);
            if (gate == null || gate.isControllerRemoved() || !gate.isFormed() || gate.isWorkPaused()) {
                return ChannelStatus.NONE;
            }
        }
        int allocated = allocatedChannels();
        Claim mainClaim = claims.get(target.channelRequest());
        if (mainClaim == null || !mainClaim.serves(target) || allocated < mainClaim.requiredThrough) {
            return new ChannelStatus(requiredChannels, allocated, MAX_CHANNELS, ChannelStatus.Supply.HOST_MISSING);
        }
        boolean partsSupplied = true;
        for (ChannelRequest partRequest : target.partChannelRequests()) {
            if (partRequest.demand() <= 0) {
                continue;
            }
            Claim partClaim = claims.get(partRequest);
            if (partClaim != null) {
                if (!partClaim.serves(target) || allocated < partClaim.requiredThrough) {
                    partsSupplied = false;
                    break;
                }
            } else if (!partRequest.isOnline()) {
                partsSupplied = false;
                break;
            }
        }
        ChannelStatus.Supply supply = !partsSupplied || allocated < requiredChannels
                ? ChannelStatus.Supply.INSUFFICIENT
                : ChannelStatus.Supply.NORMAL;
        return new ChannelStatus(requiredChannels, allocated, MAX_CHANNELS, supply);
    }

    @Override
    public boolean isNetworkConnected(ControllerHost target) {
        if (target == null || isRemoved()) {
            return false;
        }
        Claim claim = claims.get(target.channelRequest());
        return claim != null && claim.isOnlineFor(target);
    }

    @Override
    public double extractAEPower(ControllerHost controller, double amount, boolean simulate) {
        if (!isNetworkConnected(controller)) {
            return 0;
        }
        double clamped = MathUtils.clamp(amount, 0.0D, (double) Long.MAX_VALUE);
        if (clamped <= 0) {
            return 0;
        }
        return getMainNode()
                .getGrid()
                .getEnergyService()
                .extractAEPower(clamped, simulate ? Actionable.SIMULATE : Actionable.MODULATE, PowerMultiplier.CONFIG);
    }

    @Override
    public double getAvailableAEPower(ControllerHost controller) {
        return isNetworkConnected(controller)
                ? getMainNode().getGrid().getEnergyService().getStoredPower()
                : 0;
    }

    @Override
    public long insertProduct(ControllerHost controller, AEKey key, long amount) {
        return isNetworkConnected(controller)
                ? getMainNode()
                        .getGrid()
                        .getStorageService()
                        .getInventory()
                        .insert(key, amount, Actionable.MODULATE, actionSource)
                : 0;
    }

    @Override
    public boolean isHatchRemoved() {
        return isRemoved();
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

    @Override
    public NetworkPart network() {
        return this;
    }

    @Override
    public boolean isRecipeIsolated() {
        return false;
    }

    @Override
    public void onReady() {
        super.onReady();
        updateChannels();
    }

    private void clearChannelNodes() {
        claims.values().forEach(Claim::close);
        claims.clear();
        bindings.clear();
        extraHostGates.clear();
        requiredChannels = 0;
        for (IManagedGridNode node : channelNodes) {
            node.destroy();
        }
        channelNodes.clear();
    }

    @Override
    public void onChunkUnloaded() {
        clearChannelNodes();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        clearChannelNodes();
        super.setRemoved();
    }

    private static final class Pending {

        private final ChannelRequest request;
        private final Map<ControllerHost, ControllerHost> hosts = new LinkedHashMap<>();

        private Pending(ChannelRequest request) {
            this.request = request;
        }
    }

    private final class Claim implements ChannelRequest.Allocation {

        private final ChannelRequest request;
        private final Map<ControllerHost, ControllerHost> hosts = new LinkedHashMap<>();

        @Nullable
        private IManagedGridNode serviceNode;

        private int requiredThrough;
        private boolean advertised;

        private Claim(ChannelRequest request) {
            this.request = request;
        }

        private void setHosts(Map<ControllerHost, ControllerHost> desired) {
            hosts.clear();
            hosts.putAll(desired);
        }

        private boolean serves(ControllerHost host) {
            return hosts.containsKey(host);
        }

        @Override
        public boolean isOnline() {
            if (requiredThrough <= 0 || !baseOnline()) {
                return false;
            }
            for (Map.Entry<ControllerHost, ControllerHost> entry : hosts.entrySet()) {
                if (isHostValid(entry.getKey(), entry.getValue())) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean isOnlineFor(ControllerHost host) {
            if (host == null || requiredThrough <= 0 || !hosts.containsKey(host) || !baseOnline()) {
                return false;
            }
            return isHostValid(host, hosts.get(host));
        }

        private boolean baseOnline() {
            if (isRemoved() || level == null || !getMainNode().isActive()) {
                return false;
            }
            if (allocatedChannels() < requiredThrough) {
                return false;
            }
            if (request.services() != null) {
                return serviceNode != null
                        && serviceNode.isActive()
                        && serviceNode.getGrid() == getMainNode().getGrid();
            }
            return true;
        }

        private boolean isHostValid(ControllerHost host, @Nullable ControllerHost gate) {
            if (host.isControllerRemoved() || !host.isFormed()) {
                return false;
            }
            if (gate == null) {
                return true;
            }
            if (gate.isControllerRemoved() || !gate.isFormed() || gate.isWorkPaused()) {
                return false;
            }
            Claim gateClaim = claims.get(gate.channelRequest());
            if (gateClaim == null || !gateClaim.serves(gate)) {
                return false;
            }
            return gateClaim == this || allocatedChannels() >= gateClaim.requiredThrough;
        }

        @Nullable
        @Override
        public IManagedGridNode serviceNode() {
            return serviceNode;
        }

        private void updateServices(IGridNode mainNode) {
            var services = request.services();
            if (services == null) {
                return;
            }
            if (serviceNode == null) {
                serviceNode = createInternalNode(request.owner(), mainNode);
                services.register(serviceNode);
                serviceNode.create(level, worldPosition);
                GridHelper.createConnection(mainNode, serviceNode.getNode());
            }
            boolean online = request.isOnline();
            if (online != advertised) {
                advertised = online;
                services.refresh(serviceNode);
            }
        }

        private void close() {
            request.unbind(this);
            if (serviceNode != null) {
                serviceNode.destroy();
                serviceNode = null;
            }
        }
    }
}
