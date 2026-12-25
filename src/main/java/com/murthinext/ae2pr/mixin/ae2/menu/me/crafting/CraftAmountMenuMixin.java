package com.murthinext.ae2pr.mixin.ae2.menu.me.crafting;

import appeng.api.storage.ISubMenuHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.crafting.CraftAmountMenu;
import com.murthinext.ae2pr.integration.ae2.repeat_order.RepeatOrderConstants;
import com.murthinext.ae2pr.integration.ae2.repeat_order.RepeatRoundsHolder;
import com.murthinext.ae2pr.integration.ae2.repeat_order.ServerRepeatRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在合成数量选择菜单中维护、同步并恢复玩家的重复下单轮数。
 *
 * <ul>
 *     <li>实现 {@link RepeatRoundsHolder}：通过 {@code @GuiSync(30)} 同步 {@code ae2pr$repeatRounds} 字段。</li>
 *     <li>{@code <init>}（TAIL）：注册设置重复轮数的客户端动作；若玩家刚从确认界面返回，则从 {@link ServerRepeatRegistry} 消费并回填先前轮数。</li>
 * </ul>
 */
@Mixin(value = CraftAmountMenu.class, remap = false)
public abstract class CraftAmountMenuMixin extends AEBaseMenu implements RepeatRoundsHolder {

    @Unique
    @GuiSync(30)
    public int ae2pr$repeatRounds = 1;

    public CraftAmountMenuMixin(MenuType<?> menuType, int id, Inventory playerInventory, Object host) {
        super(menuType, id, playerInventory, host);
    }

    @Inject(
            method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lappeng/api/storage/ISubMenuHost;)V",
            at = @At("TAIL"))
    private void ae2pr$initRepeatRounds(int id, Inventory playerInventory, ISubMenuHost host, CallbackInfo ci) {
        this.registerClientAction(
                RepeatOrderConstants.ACTION_SET_REPEAT_ROUNDS, Integer.class, this::ae2pr$setRepeatRounds);

        // 从确认界面返回时恢复轮数（确认菜单关闭时写入恢复队列）
        if (getPlayer() instanceof ServerPlayer serverPlayer) {
            var restored = ServerRepeatRegistry.consumeRestore(serverPlayer.getUUID());
            if (restored != null && restored > 1) {
                this.ae2pr$repeatRounds = restored;
            }
        }
    }

    @Override
    public int ae2pr$getRepeatRounds() {
        return this.ae2pr$repeatRounds;
    }

    @Override
    public void ae2pr$setRepeatRounds(int rounds) {
        this.ae2pr$repeatRounds = Math.max(1, rounds);
    }
}
