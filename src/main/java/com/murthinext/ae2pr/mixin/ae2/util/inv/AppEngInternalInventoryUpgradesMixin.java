package com.murthinext.ae2pr.mixin.ae2.util.inv;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.util.inv.AppEngInternalInventory;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import java.util.Arrays;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为受支持非样板供应器机器的升级库存原地扩容 1 个槽位，保留原库存实例、过滤规则与保存回调。
 *
 * <ul>
 *     <li>实现 {@link SuperStackSupport.AppendableUpgrades#ae2pr$appendUpgradeSlot()}：在未扩容且目标为受支持非样板供应器机器的 {@link IUpgradeInventory} 时，扩容 {@code stacks} 与 {@code maxStack}（新槽上限为 1）。</li>
 *     <li>{@code readFromNBT}（HEAD）：读取 NBT 前先执行槽位追加，保证额外升级槽正常读档。</li>
 *     <li>{@code writeToNBT}（HEAD）：写入 NBT 前先执行槽位追加，保证额外升级槽正常存档。</li>
 * </ul>
 */
@Mixin(value = AppEngInternalInventory.class, priority = 500, remap = false)
public abstract class AppEngInternalInventoryUpgradesMixin implements SuperStackSupport.AppendableUpgrades {

    @Mutable
    @Final
    @Shadow
    private NonNullList<ItemStack> stacks;

    @Mutable
    @Final
    @Shadow
    private int[] maxStack;

    @Unique
    private boolean ae2pr$appended;

    @Override
    public void ae2pr$appendUpgradeSlot() {
        if (this.ae2pr$appended) {
            return;
        }
        if (!((Object) this instanceof IUpgradeInventory upgrades)) {
            return;
        }
        var machine = upgrades.getUpgradableItem();
        if (!SuperStackSupport.isSupportedMachine(machine)) {
            return;
        }

        if (SuperStackSupport.isProviderMachine(machine)) {
            return;
        }
        var grown = NonNullList.withSize(this.stacks.size() + 1, ItemStack.EMPTY);
        for (int i = 0; i < this.stacks.size(); i++) {
            grown.set(i, this.stacks.get(i));
        }
        this.stacks = grown;

        var limits = Arrays.copyOf(this.maxStack, this.maxStack.length + 1);
        limits[limits.length - 1] = 1;
        this.maxStack = limits;

        this.ae2pr$appended = true;
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"))
    private void ae2pr$appendBeforeRead(CompoundTag data, String name, CallbackInfo ci) {
        ae2pr$appendUpgradeSlot();
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"))
    private void ae2pr$appendBeforeWrite(CompoundTag data, String name, CallbackInfo ci) {
        ae2pr$appendUpgradeSlot();
    }
}
