package com.murthinext.ae2pr.mixin.ae2cs.common.me.logic;

import appeng.util.ConfigInventory;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为 AE2CS 独立实现的 {@code IntegratedInterfaceLogic} 绑定超级堆叠支持。
 *
 * <ul>
 *     <li>{@code <init>}（TAIL）：构造完成后将 {@code configInv} 与 {@code storage} 绑定至 {@link SuperStackSupport}。</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "io.github.lounode.ae2cs.common.me.logic.IntegratedInterfaceLogic", remap = false)
public abstract class IntegratedInterfaceLogicMixin {

    @Shadow(remap = false)
    @Final
    private ConfigInventory configInv;

    @Shadow(remap = false)
    @Final
    private ConfigInventory storage;

    @Inject(
            method =
                    "<init>(Lappeng/api/networking/IManagedGridNode;Lio/github/lounode/ae2cs/common/me/logic/IntegratedInterfaceHost;II)V",
            at = @At("TAIL"),
            remap = false)
    private void ae2pr$bindInventory(CallbackInfo ci) {
        SuperStackSupport.bind(this.configInv, this);
        SuperStackSupport.bind(this.storage, this);
    }
}
