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

// 统一在菜单补升级槽：先追加槽位，再按库存索引跳过已存在的槽对象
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
