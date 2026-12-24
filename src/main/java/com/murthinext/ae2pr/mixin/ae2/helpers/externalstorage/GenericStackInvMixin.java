package com.murthinext.ae2pr.mixin.ae2.helpers.externalstorage;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.helpers.externalstorage.GenericStackInv;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// 装卡后所有 AEKey 的堆叠上限统一为 INT MAX，移卡后保留已有超量存量
@Mixin(value = GenericStackInv.class, priority = 500, remap = false)
public abstract class GenericStackInvMixin implements SuperStackSupport.Target {

    @Unique
    private static final int AE2PR_MAX_RESOLVE_ATTEMPTS = 8;

    @Shadow
    @Final
    protected GenericStack[] stacks;

    @Unique
    @Nullable
    private BooleanSupplier ae2pr$check;

    @Unique
    private int ae2pr$resolveAttempts;

    @Override
    public void ae2pr$setOwner(@Nullable Object owner) {
        this.ae2pr$check = owner == null ? null : () -> SuperStackSupport.hasCard(owner);
    }

    @Override
    public boolean ae2pr$isManaged() {
        return ae2pr$resolveOwner();
    }

    @Override
    public void ae2pr$setSyncedStack(int slot, @Nullable GenericStack stack) {
        if (slot >= 0 && slot < this.stacks.length) {
            this.stacks[slot] = stack;
        }
    }

    @ModifyReturnValue(method = "getMaxAmount", at = @At("RETURN"), remap = false)
    private long ae2pr$boostMaxAmount(long original, @Local(argsOnly = true) AEKey key) {
        return key != null && ae2pr$isBoosted(key.getType())
                ? Math.max(original, SuperStackSupport.boostedAmount())
                : original;
    }

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"), remap = false)
    private long ae2pr$boostCapacity(long original, @Local(argsOnly = true) AEKeyType type) {
        return ae2pr$isBoosted(type) ? Math.max(original, SuperStackSupport.boostedAmount()) : original;
    }

    /** setStack 的两处容量判定改为 max(真实上限, 同槽同 key 的原存量)，移卡后不把超量截回原值。 */
    @ModifyExpressionValue(
            method = "setStack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/helpers/externalstorage/GenericStackInv;getMaxAmount(Lappeng/api/stacks/AEKey;)J"),
            remap = false)
    private long ae2pr$limitForMove(
            long original,
            @Local(argsOnly = true) int slot,
            @Local(argsOnly = true) @Nullable GenericStack replacement) {
        if (replacement == null || !ae2pr$isManaged()) {
            return original;
        }
        AEKey key = replacement.what();
        if (key == null || slot < 0 || slot >= this.stacks.length) {
            return original;
        }
        GenericStack previous = this.stacks[slot];
        if (previous == null || !key.equals(previous.what())) {
            return original;
        }
        return Math.max(original, previous.amount());
    }

    /** 宿主显式绑定优先，否则从监听器反查；构造期可能拿不到宿主，重试有限次后放弃。 */
    @Unique
    private boolean ae2pr$resolveOwner() {
        if (this.ae2pr$check != null) {
            return true;
        }
        if (this.ae2pr$resolveAttempts >= AE2PR_MAX_RESOLVE_ATTEMPTS) {
            return false;
        }
        this.ae2pr$resolveAttempts++;
        var owner = SuperStackSupport.resolveStorageOwner((GenericStackInv) (Object) this);
        if (owner == null) {
            return false;
        }
        ae2pr$setOwner(owner);
        return true;
    }

    @Override
    public boolean ae2pr$isBoosted(AEKeyType type) {
        return type != null && ae2pr$resolveOwner() && this.ae2pr$check.getAsBoolean();
    }
}
