package com.murthinext.ae2pr.mixin.ae2.parts.crafting;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.parts.crafting.PatternProviderPart;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为 {@link PatternProviderPart} 线缆部件接入升级接口并在入世后绑定返回库存。
 *
 * <ul>
 *     <li>实现 {@link IUpgradeableObject#getUpgrades()}：支持 Shift+右键插卡，并委托 {@link SuperStackSupport#providerUpgrades} 解析升级库存。</li>
 *     <li>{@code addToWorld}（TAIL）：部件加入世界后将逻辑层的返回库存绑定到 {@link SuperStackSupport}。</li>
 * </ul>
 */
@Mixin(value = PatternProviderPart.class, priority = 500, remap = false)
public abstract class PatternProviderPartMixin implements IUpgradeableObject {

    @Inject(method = "addToWorld", at = @At("TAIL"))
    private void ae2pr$bindOnAddToWorld(CallbackInfo ci) {
        var logic = ((PatternProviderPart) (Object) this).getLogic();
        if (logic != null) {
            SuperStackSupport.bind(logic.getReturnInv(), logic);
        }
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return SuperStackSupport.providerUpgrades(((PatternProviderPart) (Object) this).getLogic());
    }
}
