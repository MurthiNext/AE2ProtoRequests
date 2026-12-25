package com.murthinext.ae2pr.mixin.ae2.helpers;

import appeng.api.networking.IManagedGridNode;
import appeng.helpers.InterfaceLogic;
import appeng.helpers.InterfaceLogicHost;
import appeng.util.ConfigInventory;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 将 ME 接口的内部存储与配置库存绑定到超级堆叠支持，使装卡后能够识别宿主并扩容。
 *
 * <ul>
 *     <li>{@code <init>}（TAIL）：在构造完成后将 {@code storage} 与 {@code config} 绑定至 {@link SuperStackSupport}。</li>
 * </ul>
 */
@Mixin(value = InterfaceLogic.class, priority = 1200, remap = false)
public abstract class InterfaceLogicUpgradesMixin {

    @Shadow
    @Final
    private ConfigInventory storage;

    @Shadow
    @Final
    private ConfigInventory config;

    @Inject(
            method =
                    "<init>(Lappeng/api/networking/IManagedGridNode;Lappeng/helpers/InterfaceLogicHost;Lnet/minecraft/world/item/Item;I)V",
            at = @At("TAIL"),
            require = 0)
    private void ae2pr$bindStorage(
            IManagedGridNode gridNode, InterfaceLogicHost host, Item is, int slots, CallbackInfo ci) {
        SuperStackSupport.bind(this.storage, (InterfaceLogic) (Object) this);
        SuperStackSupport.bind(this.config, (InterfaceLogic) (Object) this);
    }
}
