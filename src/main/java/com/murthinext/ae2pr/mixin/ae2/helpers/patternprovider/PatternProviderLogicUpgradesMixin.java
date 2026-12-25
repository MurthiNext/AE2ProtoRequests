package com.murthinext.ae2pr.mixin.ae2.helpers.patternprovider;

import appeng.api.networking.IManagedGridNode;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为 AE2 样板供应器逻辑补充按需创建的兜底升级库存，并绑定返回库存以支持超级堆叠卡。
 *
 * <ul>
 *     <li>实现 {@link SuperStackSupport.ProviderUpgrades#ae2pr$getProviderUpgrades()}：在第三方未接管且机器受支持时懒创建 1 格兜底升级库存。</li>
 *     <li>{@code <init>}（TAIL）：将样板供应器的返回库存绑定到 {@link SuperStackSupport}。</li>
 *     <li>{@code readFromNBT}（HEAD）：当受支持机器生效库存为本模组兜底库存时读取升级 NBT。</li>
 *     <li>{@code writeToNBT}（TAIL）：当兜底库存生效时持久化升级 NBT。</li>
 *     <li>{@code addDrops}（TAIL）：当兜底库存生效时将非空升级卡加入掉落列表。</li>
 *     <li>{@code clearContent}（TAIL）：当兜底库存生效时清空升级库存。</li>
 * </ul>
 */
@Mixin(value = PatternProviderLogic.class, priority = 500, remap = false)
public abstract class PatternProviderLogicUpgradesMixin implements SuperStackSupport.ProviderUpgrades {

    @Shadow
    @Final
    private PatternProviderLogicHost host;

    @Unique
    @Nullable
    private IUpgradeInventory ae2pr$upgrades;

    @Inject(
            method =
                    "<init>(Lappeng/api/networking/IManagedGridNode;Lappeng/helpers/patternprovider/PatternProviderLogicHost;I)V",
            at = @At("TAIL"))
    private void ae2pr$bindReturnInv(
            IManagedGridNode mainNode, PatternProviderLogicHost host, int patternSize, CallbackInfo ci) {
        var logic = (PatternProviderLogic) (Object) this;
        SuperStackSupport.bind(logic.getReturnInv(), logic);
    }

    @Override
    public IUpgradeInventory ae2pr$getProviderUpgrades() {
        if ((Object) this instanceof IUpgradeableObject) {
            return UpgradeInventories.empty();
        }
        // 未登记的机器不提供本模组 fallback，避免无谓库存与存档
        var machine = this.host.getTerminalIcon().getItem();
        if (!SuperStackSupport.isSupportedMachine(machine)) {
            return UpgradeInventories.empty();
        }
        if (this.ae2pr$upgrades == null) {
            this.ae2pr$upgrades = UpgradeInventories.forMachine(machine, 1, this.host::saveChanges);
        }
        return this.ae2pr$upgrades;
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"))
    private void ae2pr$loadUpgrades(CompoundTag tag, CallbackInfo ci) {
        // 未登记机器不碰任何升级数据
        if (!SuperStackSupport.isSupportedMachine(this.host.getTerminalIcon().getItem())) {
            return;
        }
        var logic = (PatternProviderLogic) (Object) this;
        var inventory = SuperStackSupport.upgradesOf(logic);
        // 只有解析结果就是本模组 fallback 时才读自己的键，第三方库存自行处理
        if (inventory == this.ae2pr$upgrades) {
            inventory.readFromNBT(tag, SuperStackSupport.NBT_PROVIDER_UPGRADES);
        }
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"))
    private void ae2pr$saveUpgrades(CompoundTag tag, CallbackInfo ci) {
        if (ae2pr$fallbackActive()) {
            this.ae2pr$upgrades.writeToNBT(tag, SuperStackSupport.NBT_PROVIDER_UPGRADES);
        }
    }

    @Inject(method = "addDrops", at = @At("TAIL"))
    private void ae2pr$dropUpgrades(List<ItemStack> drops, CallbackInfo ci) {
        if (!ae2pr$fallbackActive()) {
            return;
        }
        for (var stack : this.ae2pr$upgrades) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
    }

    @Inject(method = "clearContent", at = @At("TAIL"))
    private void ae2pr$clearUpgrades(CallbackInfo ci) {
        if (ae2pr$fallbackActive()) {
            this.ae2pr$upgrades.clear();
        }
    }

    /** 只有生效库存就是本模组 fallback 时才读写/掉落自己的数据。 */
    @Unique
    private boolean ae2pr$fallbackActive() {
        return this.ae2pr$upgrades != null
                && SuperStackSupport.upgradesOf((PatternProviderLogic) (Object) this) == this.ae2pr$upgrades;
    }
}
