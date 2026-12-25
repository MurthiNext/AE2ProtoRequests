package com.murthinext.ae2pr.mixin.ae2.menu;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantic;
import appeng.menu.slot.AppEngSlot;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在菜单构建升级槽时统一为受支持机器追加额外升级槽并防止重复注册。
 *
 * <ul>
 *     <li>{@code setupUpgrades}（HEAD）：对受超级堆叠卡支持的机器调用 {@link SuperStackSupport#appendUpgradeSlot} 原地扩容升级库存。</li>
 *     <li>{@code setupUpgrades}（WrapOperation on {@code AEBaseMenu#addSlot}）：若菜单中已存在同一升级库存与索引对应的槽位则跳过重复添加。</li>
 * </ul>
 */
@Mixin(value = AEBaseMenu.class, priority = 500, remap = false)
public abstract class AEBaseMenuUpgradesMixin {

    @Inject(method = "setupUpgrades", at = @At("HEAD"))
    private void ae2pr$appendUpgradeSlot(IUpgradeInventory upgrades, CallbackInfo ci) {
        if (upgrades != null && SuperStackSupport.isSupportedMachine(upgrades.getUpgradableItem())) {
            SuperStackSupport.appendUpgradeSlot(upgrades);
        }
    }

    @WrapOperation(
            method = "setupUpgrades",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/menu/AEBaseMenu;addSlot(Lnet/minecraft/world/inventory/Slot;Lappeng/menu/SlotSemantic;)Lnet/minecraft/world/inventory/Slot;"))
    private Slot ae2pr$dedupUpgradeSlot(
            AEBaseMenu instance,
            Slot slot,
            SlotSemantic semantic,
            Operation<Slot> original,
            @Local(argsOnly = true) IUpgradeInventory upgrades) {
        if (upgrades != null
                && SuperStackSupport.isSupportedMachine(upgrades.getUpgradableItem())
                && slot instanceof AppEngSlot aeSlot
                && ae2pr$hasSlot(instance, upgrades, aeSlot.getContainerSlot())) {
            return slot;
        }
        return original.call(instance, slot, semantic);
    }

    @Unique
    private static boolean ae2pr$hasSlot(AEBaseMenu menu, IUpgradeInventory upgrades, int index) {
        for (Slot slot : menu.slots) {
            if (slot instanceof AppEngSlot aeSlot
                    && aeSlot.getInventory() == upgrades
                    && aeSlot.getContainerSlot() == index) {
                return true;
            }
        }
        return false;
    }
}
