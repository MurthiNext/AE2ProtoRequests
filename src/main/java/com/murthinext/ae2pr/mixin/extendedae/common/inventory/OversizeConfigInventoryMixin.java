package com.murthinext.ae2pr.mixin.extendedae.common.inventory;

import appeng.api.stacks.AEKey;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// ExtendedAE ME超大接口：自定义 config 不回调父类 getMaxAmount，这里补上装卡后的扩容判定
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
