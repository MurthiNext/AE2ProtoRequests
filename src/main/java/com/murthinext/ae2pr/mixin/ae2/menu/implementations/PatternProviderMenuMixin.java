package com.murthinext.ae2pr.mixin.ae2.menu.implementations;

import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.implementations.PatternProviderMenu;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 为 AE2 样板供应器菜单及其附属子类菜单挂载解析后的升级库存槽位。
 *
 * <ul>
 *     <li>{@code <init>}（TAIL）：调用 {@code setupUpgrades} 注册 {@link SuperStackSupport#providerUpgrades} 解析得到的升级库存。</li>
 * </ul>
 */
@Mixin(value = PatternProviderMenu.class, priority = 500, remap = false)
public abstract class PatternProviderMenuMixin extends AEBaseMenu {

    @Shadow
    @Final
    protected PatternProviderLogic logic;

    public PatternProviderMenuMixin(
            MenuType<?> menuType, int id, Inventory playerInventory, PatternProviderLogicHost host) {
        super(menuType, id, playerInventory, host);
    }

    @Inject(
            method =
                    "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/helpers/patternprovider/PatternProviderLogicHost;)V",
            at = @At("TAIL"))
    private void ae2pr$setupUpgrades(
            MenuType<?> menuType, int id, Inventory playerInventory, PatternProviderLogicHost host, CallbackInfo ci) {
        this.setupUpgrades(SuperStackSupport.providerUpgrades(this.logic));
    }
}
