package com.murthinext.ae2pr.third_party.merequester.compat.mixin;

import appeng.helpers.InventoryAction;
import appeng.menu.AEBaseMenu;
import com.almostreliable.merequester.requester.abstraction.AbstractRequesterMenu;
import com.murthinext.ae2pr.third_party.merequester.RedstoneRequesterBlockEntity;
import com.murthinext.ae2pr.third_party.merequester.abstraction.RequesterMenuActions;
import com.murthinext.ae2pr.third_party.merequester.compat.IOurRequesterTerminalHost;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拦截 ME Requester 抽象请求器菜单的服务端动作，使本模组红石请求器的条目能在其终端中被修改。
 *
 * <ul>
 *     <li>{@code updateRequesterNumbers}（HEAD）：命中本模组请求器 ID 时更新对应条目的请求数量（忽略 {@code batch} 字段）并取消原逻辑。</li>
 *     <li>{@code updateRequesterState}（HEAD）：命中本模组请求器 ID 时切换对应条目的启用状态并取消原逻辑。</li>
 *     <li>{@code doAction}（HEAD）：命中本模组请求器 ID 时委托 {@link RequesterMenuActions#apply} 处理槽位标记操作并取消原逻辑。</li>
 * </ul>
 */
@Mixin(value = AbstractRequesterMenu.class, remap = false)
public class AbstractRequesterMenuMixin {

    @Inject(method = "updateRequesterNumbers", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$updateNumbers(
            long requesterId, int requestIndex, long amount, long ignoredBatch, CallbackInfo ci) {
        var be = ae2pr$our(this, requesterId);
        if (be == null) {
            return;
        }
        var list = be.getRequests();
        if (list.isValidIndex(requestIndex)) {
            // 本模组的请求器不再支持重复下单，ME Requester 终端的 batch 字段在此忽略
            list.get(requestIndex).updateAmount(amount);
        }
        ci.cancel();
    }

    @Inject(method = "updateRequesterState", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$updateState(long requesterId, int requestIndex, boolean state, CallbackInfo ci) {
        var be = ae2pr$our(this, requesterId);
        if (be == null) {
            return;
        }
        var list = be.getRequests();
        if (list.isValidIndex(requestIndex)) {
            list.get(requestIndex).updateState(state);
        }
        ci.cancel();
    }

    @Inject(method = "doAction", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2pr$doAction(ServerPlayer player, InventoryAction action, int slot, long id, CallbackInfo ci) {
        var be = ae2pr$our(this, id);
        if (be == null) {
            return;
        }
        RequesterMenuActions.apply((AEBaseMenu) (Object) this, be.getRequests(), action, slot);
        ci.cancel();
    }

    @Nullable
    @Unique
    private static RedstoneRequesterBlockEntity ae2pr$our(Object self, long id) {
        if (self instanceof IOurRequesterTerminalHost host) {
            return host.ae2pr$getOurRequester(id);
        }
        return null;
    }
}
