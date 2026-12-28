package com.murthinext.ae2pr.third_party.merequester.compat.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.GenericStack;
import com.almostreliable.merequester.platform.Platform;
import com.almostreliable.merequester.requester.Requests;
import com.almostreliable.merequester.requester.abstraction.AbstractRequesterMenu;
import com.almostreliable.merequester.terminal.RequesterTerminalMenu;
import com.murthinext.ae2pr.third_party.merequester.RedstoneRequesterBlockEntity;
import com.murthinext.ae2pr.third_party.merequester.compat.IOurRequesterTerminalHost;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 将网络中激活的本模组红石请求器同步到 ME Requester 的请求器终端菜单中（按非负坐标 ID 区分于 ME Requester 自身的负数 ID）。
 *
 * <ul>
 *     <li>实现 {@link IOurRequesterTerminalHost#ae2pr$getOurRequester(long)}：按同步 ID 查询当前缓存的 {@link RedstoneRequesterBlockEntity}。</li>
 *     <li>{@code sendFullUpdate}（TAIL）：服务端全量刷新后清空差量缓存，并将本模组请求器条目以 ME Requester 的 NBT 格式全量发送给客户端。</li>
 *     <li>{@code sendPartialUpdate}（TAIL）：服务端增量刷新时检查请求器 ID 与名称总览，若发生增删或改名则回退到 {@code sendFullUpdate}，否则增量同步变更条目。</li>
 * </ul>
 */
@Mixin(value = RequesterTerminalMenu.class, remap = false)
public abstract class RequesterTerminalMenuMixin implements IOurRequesterTerminalHost {

    @Shadow(remap = false)
    protected abstract void sendFullUpdate(IGrid grid);

    @Unique
    private Map<Long, RedstoneRequesterBlockEntity> ae2pr$ourById;

    @Unique
    private Map<Long, CompoundTag> ae2pr$lastSent;

    // 上一次同步给客户端的“id → 名称”总览：变化时说明增删或重命名，客户端旧数据无法增量修正
    @Unique
    private Map<Long, String> ae2pr$lastOverview;

    /**
     * 本 mixin 有多个字段初始化器时，Mixin 只会把其中一个注入目标构造器，其余被静默丢弃，
     * 首次同步便会读到 null 映射。因此改在用到之前显式初始化。
     */
    @Unique
    private void ae2pr$ensureState() {
        if (ae2pr$ourById != null) {
            return;
        }
        ae2pr$ourById = new HashMap<>();
        ae2pr$lastSent = new HashMap<>();
        ae2pr$lastOverview = Map.of();
    }

    @Override
    @Nullable
    public RedstoneRequesterBlockEntity ae2pr$getOurRequester(long id) {
        return ae2pr$ourById == null ? null : ae2pr$ourById.get(id);
    }

    // 整体刷新已经清空并重建了客户端数据，本模组的缓存随之失效，重新全量发送
    @Inject(method = "sendFullUpdate", at = @At("TAIL"), remap = false)
    private void ae2pr$syncAfterFullUpdate(IGrid grid, CallbackInfo ci) {
        if (((RequesterTerminalMenu) (Object) this).isClientSide()) {
            return;
        }
        ae2pr$ensureState();
        ae2pr$lastSent.clear();
        ae2pr$sendAll(grid);
    }

    @Inject(method = "sendPartialUpdate", at = @At("TAIL"), remap = false)
    private void ae2pr$syncAfterPartialUpdate(CallbackInfo ci) {
        var menu = (RequesterTerminalMenu) (Object) this;
        if (menu.isClientSide()) {
            return;
        }
        ae2pr$ensureState();
        var grid = ae2pr$getGrid(menu);
        if (grid == null) {
            return;
        }

        // 请求器增删或改名时，客户端旧数据无法按 id 增量修正，退化为一次整体刷新
        if (!ae2pr$overview(grid).equals(ae2pr$lastOverview)) {
            sendFullUpdate(grid);
            return;
        }
        ae2pr$sendAll(grid);
    }

    @Unique
    private void ae2pr$sendAll(IGrid grid) {
        var menu = (RequesterTerminalMenu) (Object) this;
        if (menu.isClientSide()) {
            return;
        }
        ae2pr$ensureState();

        var machines = grid.getActiveMachines(RedstoneRequesterBlockEntity.class);
        ae2pr$lastOverview = ae2pr$overview(grid);
        ae2pr$ourById.clear();
        for (var be : machines) {
            var id = ae2pr$idFor(be);
            ae2pr$ourById.put(id, be);
            ae2pr$send(menu, be, id);
        }
    }

    @Unique
    private static Map<Long, String> ae2pr$overview(IGrid grid) {
        var overview = new TreeMap<Long, String>();
        for (var be : grid.getActiveMachines(RedstoneRequesterBlockEntity.class)) {
            overview.put(ae2pr$idFor(be), be.getTerminalName().getString());
        }
        return overview;
    }

    // 混入维度哈希并取非负位：ME Requester 自身 id 从 Long.MIN_VALUE 递增为负数，避免跨维度同坐标冲突
    @Unique
    private static long ae2pr$idFor(RedstoneRequesterBlockEntity be) {
        long posBits = be.getBlockPos().asLong();
        long dimBits = be.getLevel() != null
                ? Integer.toUnsignedLong(be.getLevel().dimension().location().hashCode()) << 32
                : 0L;
        return (posBits ^ dimBits) & Long.MAX_VALUE;
    }

    @Unique
    private static IGrid ae2pr$getGrid(RequesterTerminalMenu menu) {
        if (menu.getTarget() instanceof IActionHost host) {
            var node = host.getActionableNode();
            if (node != null && node.isActive()) {
                return node.getGrid();
            }
        }
        return null;
    }

    @Unique
    private void ae2pr$send(RequesterTerminalMenu menu, RedstoneRequesterBlockEntity be, long id) {
        // 用 ME Requester 的 Requests 结构把本机条目转成其 NBT 格式
        var mirror = new Requests(null);
        var count = Math.min(mirror.size(), be.getRequests().size());
        for (var i = 0; i < count; i++) {
            var entry = be.getRequests().get(i);
            if (entry.getKey() == null) {
                continue;
            }
            mirror.setStack(i, new GenericStack(entry.getKey(), Math.max(1, entry.getAmount())));
            mirror.get(i).updateState(entry.getState());
        }

        var tag = mirror.serialize();
        tag.putString(AbstractRequesterMenu.UNIQUE_NAME_ID, be.getTerminalName().getString());
        tag.putLong(AbstractRequesterMenu.SORT_BY_ID, be.getSortValue());

        if (tag.equals(ae2pr$lastSent.get(id))) {
            return;
        }
        ae2pr$lastSent.put(id, tag);
        Platform.sendInventoryData(menu.getPlayer(), id, tag);
    }
}
