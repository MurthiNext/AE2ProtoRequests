package com.murthinext.ae2pr.mixin.extendedae.common.inventory;

import appeng.api.stacks.AEKey;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 为 ExtendedAE 的 {@code OversizeConfigInv} 补充超级堆叠卡扩容判定（该类重写了 {@code getMaxAmount} 且不回调父类）。
 *
 * <ul>
 *     <li>{@code getMaxAmount}（ModifyReturnValue at RETURN）：当实例已接入 {@link SuperStackSupport.Target} 且对应键类型处于扩容态时，将上限提升至不低于 {@link SuperStackSupport#boostedAmount()}。</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.inventory.OversizeConfigInv", remap = false)
public abstract class OversizeConfigInventoryMixin {

    @ModifyReturnValue(method = "getMaxAmount(Lappeng/api/stacks/AEKey;)J", at = @At("RETURN"), remap = false)
    private long ae2pr$boostMaxAmount(long original, @Local(argsOnly = true) AEKey key) {
        if (key != null
                && (Object) this instanceof SuperStackSupport.Target target
                && target.ae2pr$isBoosted(key.getType())) {
            return Math.max(original, SuperStackSupport.boostedAmount());
        }
        return original;
    }
}
