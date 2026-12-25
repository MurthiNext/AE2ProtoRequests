package com.murthinext.ae2pr.mixin.advanced_ae.common.logic;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.helpers.patternprovider.PatternProviderReturnInventory;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.pedroksl.advanced_ae.common.logic.AdvPatternProviderLogicHost;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为 AdvancedAE 的 {@code AdvPatternProviderLogic} 补充兜底升级库存，并在返回库存上启用超级堆叠支持。
 *
 * <ul>
 *     <li>实现 {@link SuperStackSupport.ProviderUpgrades#ae2pr$getProviderUpgrades()}：第三方未接管升级库存时按需创建 1 格升级库存。</li>
 *     <li>{@code <init>}（TAIL）：将返回库存与当前逻辑实例绑定至 {@link SuperStackSupport}。</li>
 *     <li>{@code readFromNBT}（HEAD）：先触发升级库存解析，若启用本模组兜底库存则读取升级 NBT。</li>
 *     <li>{@code writeToNBT}（TAIL）：若启用本模组兜底库存则持久化升级 NBT。</li>
 *     <li>{@code addDrops}（TAIL）：将兜底库存中非空的升级卡加入掉落物列表。</li>
 *     <li>{@code clearContent}（TAIL）：清空本模组兜底升级库存。</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "net.pedroksl.advanced_ae.common.logic.AdvPatternProviderLogic", remap = false)
public abstract class AdvancedPatternProviderLogicMixin implements SuperStackSupport.ProviderUpgrades {

    @Shadow(remap = false)
    @Final
    private AdvPatternProviderLogicHost host;

    /** 目标即 AE2 的返回库存类型，避免在方法体里做 AAE 类型的强转。 */
    @Shadow(remap = false)
    public abstract PatternProviderReturnInventory getReturnInv();

    @Unique
    private IUpgradeInventory ae2pr$upgrades = UpgradeInventories.empty();

    @Unique
    private boolean ae2pr$upgradesCreated;

    @Inject(
            method =
                    "<init>(Lappeng/api/networking/IManagedGridNode;Lnet/pedroksl/advanced_ae/common/logic/AdvPatternProviderLogicHost;I)V",
            at = @At("TAIL"),
            remap = false)
    private void ae2pr$initUpgrades(CallbackInfo ci) {
        SuperStackSupport.bind(this.getReturnInv(), this);
    }

    @Override
    public IUpgradeInventory ae2pr$getProviderUpgrades() {
        // 第三方已接管升级库存时不建兜底
        if ((Object) this instanceof IUpgradeableObject) {
            return UpgradeInventories.empty();
        }
        if (!this.ae2pr$upgradesCreated && this.host != null) {
            this.ae2pr$upgradesCreated = true;
            this.ae2pr$upgrades =
                    UpgradeInventories.forMachine(this.host.getTerminalIcon().getItem(), 1, this.host::saveChanges);
        }
        return this.ae2pr$upgrades;
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = false)
    private void ae2pr$loadUpgrades(CompoundTag tag, CallbackInfo ci) {
        // 先解析生效库存，让本模组的兜底库存先就位再读档
        SuperStackSupport.providerUpgrades(this);
        if (this.ae2pr$upgradesCreated) {
            this.ae2pr$upgrades.readFromNBT(tag, SuperStackSupport.NBT_PROVIDER_UPGRADES);
        }
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = false)
    private void ae2pr$saveUpgrades(CompoundTag tag, CallbackInfo ci) {
        if (this.ae2pr$upgradesCreated) {
            this.ae2pr$upgrades.writeToNBT(tag, SuperStackSupport.NBT_PROVIDER_UPGRADES);
        }
    }

    @Inject(method = "addDrops", at = @At("TAIL"), remap = false)
    private void ae2pr$dropUpgrades(List<ItemStack> drops, CallbackInfo ci) {
        if (!this.ae2pr$upgradesCreated) {
            return;
        }
        for (var stack : this.ae2pr$upgrades) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
    }

    @Inject(method = "clearContent", at = @At("TAIL"), remap = false)
    private void ae2pr$clearUpgrades(CallbackInfo ci) {
        if (this.ae2pr$upgradesCreated) {
            this.ae2pr$upgrades.clear();
        }
    }
}
