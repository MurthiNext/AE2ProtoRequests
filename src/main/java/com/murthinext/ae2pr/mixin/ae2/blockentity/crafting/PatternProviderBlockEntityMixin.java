package com.murthinext.ae2pr.mixin.ae2.blockentity.crafting;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为 {@link PatternProviderBlockEntity} 接入升级接口并在生命周期节点绑定返回库存。
 *
 * <ul>
 *     <li>实现 {@link IUpgradeableObject#getUpgrades()}：支持 Shift+右键插卡，并统一委托 {@link SuperStackSupport#providerUpgrades} 解析升级库存。</li>
 *     <li>{@code onReady}（TAIL）：方块实体就绪后将逻辑层的返回库存绑定到 {@link SuperStackSupport}。</li>
 *     <li>{@code loadTag}（TAIL）：读档后将逻辑层的返回库存绑定到 {@link SuperStackSupport}。</li>
 * </ul>
 */
@Mixin(value = PatternProviderBlockEntity.class, priority = 500, remap = false)
public abstract class PatternProviderBlockEntityMixin implements IUpgradeableObject {

    @Inject(method = "onReady", at = @At("TAIL"))
    private void ae2pr$bindOnReady(CallbackInfo ci) {
        ae2pr$bind();
    }

    @Inject(method = "loadTag", at = @At("TAIL"))
    private void ae2pr$bindOnLoad(CompoundTag tag, CallbackInfo ci) {
        ae2pr$bind();
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return SuperStackSupport.providerUpgrades(((PatternProviderBlockEntity) (Object) this).getLogic());
    }

    @Unique
    private void ae2pr$bind() {
        var logic = ((PatternProviderBlockEntity) (Object) this).getLogic();
        if (logic != null) {
            SuperStackSupport.bind(logic.getReturnInv(), logic);
        }
    }
}
