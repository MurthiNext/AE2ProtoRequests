package com.murthinext.ae2pr.mixin.advanced_ae.common;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import net.pedroksl.advanced_ae.common.logic.AdvPatternProviderLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 为 AdvancedAE 的样板供应器宿主（方块实体与线缆部件）接入超级堆叠卡升级库存解析。
 *
 * <ul>
 *     <li>实现 {@link IUpgradeableObject#getUpgrades()}：将对外暴露的升级库存统一委托给 {@link SuperStackSupport#providerUpgrades}。</li>
 * </ul>
 */
@Pseudo
@Mixin(
        targets = {
            "net.pedroksl.advanced_ae.common.entities.AdvPatternProviderEntity",
            "net.pedroksl.advanced_ae.common.parts.AdvPatternProviderPart"
        },
        remap = false)
public abstract class AdvancedPatternProviderHostMixin implements IUpgradeableObject {

    @Shadow(remap = false)
    public abstract AdvPatternProviderLogic getLogic();

    @Override
    public IUpgradeInventory getUpgrades() {
        return SuperStackSupport.providerUpgrades(this.getLogic());
    }
}
