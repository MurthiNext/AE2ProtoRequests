package com.murthinext.ae2pr.mixin.ae2.menu.implementations;

import appeng.api.util.IConfigManager;
import appeng.blockentity.misc.CellWorkbenchBlockEntity;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.CellWorkbenchMenu;
import appeng.menu.implementations.UpgradeableMenu;
import com.murthinext.ae2pr.item.cell.filter.AdvancedFilterCellItem;
import com.murthinext.ae2pr.item.dense_matter_cannon.MatterCannonConfig;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 元件工作台菜单：注册白/黑名单与物质炮破坏方块开关同步，并限制物质炮标记槽数量
@Mixin(value = CellWorkbenchMenu.class, remap = false)
public abstract class CellWorkbenchMenuMixin extends UpgradeableMenu<CellWorkbenchBlockEntity>
        implements MatterCannonConfig.WorkbenchMenuAccess {

    @Unique
    private static final String ae2pr$ACTION_SET_WHITELIST = AdvancedFilterCellItem.ACTION_SET_WHITELIST;

    @Unique
    private static final String ae2pr$ACTION_SET_BLACKLIST = AdvancedFilterCellItem.ACTION_SET_BLACKLIST;

    @Unique
    private static final String ae2pr$ACTION_SET_BLOCK_DAMAGE = MatterCannonConfig.ACTION_SET_BLOCK_DAMAGE;

    @GuiSync(72)
    @Unique
    public boolean ae2pr$cannonConfigAllowsBlockDamage = true;

    public CellWorkbenchMenuMixin(
            MenuType<?> menuType, int id, Inventory playerInventory, CellWorkbenchBlockEntity host) {
        super(menuType, id, playerInventory, host);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ae2pr$init(int id, Inventory playerInventory, CellWorkbenchBlockEntity host, CallbackInfo ci) {
        registerClientAction(ae2pr$ACTION_SET_WHITELIST, String.class, this::ae2pr$setWhitelist);
        registerClientAction(ae2pr$ACTION_SET_BLACKLIST, String.class, this::ae2pr$setBlacklist);
        registerClientAction(ae2pr$ACTION_SET_BLOCK_DAMAGE, Boolean.class, this::ae2pr$setBlockDamage);
        this.ae2pr$cannonConfigAllowsBlockDamage =
                MatterCannonConfig.isServerConfigAllowingBlockDamage(ae2pr$workbenchItem());
    }

    @Inject(method = "loadSettingsFromHost", at = @At("TAIL"))
    private void ae2pr$syncCannonConfig(IConfigManager cm, CallbackInfo ci) {
        this.ae2pr$cannonConfigAllowsBlockDamage =
                MatterCannonConfig.isServerConfigAllowingBlockDamage(ae2pr$workbenchItem());
    }

    @Inject(method = "isPartitionSlotEnabled", at = @At("HEAD"), cancellable = true)
    private void ae2pr$limitCannonPartitionSlots(int idx, CallbackInfoReturnable<Boolean> cir) {
        if (idx >= MatterCannonConfig.WORKBENCH_PARTITION_SLOTS
                && MatterCannonConfig.isEditableInWorkbench(ae2pr$workbenchItem())) {
            cir.setReturnValue(false);
        }
    }

    @Override
    public boolean ae2pr$isCannonConfigAllowingBlockDamage() {
        return this.ae2pr$cannonConfigAllowsBlockDamage;
    }

    @Unique
    private void ae2pr$setWhitelist(String value) {
        ItemStack cell = ae2pr$workbenchItem();
        if (!(cell.getItem() instanceof AdvancedFilterCellItem)) {
            return;
        }
        AdvancedFilterCellItem.setWhitelist(cell, value);
        getHost().saveChanges();
    }

    @Unique
    private void ae2pr$setBlacklist(String value) {
        ItemStack cell = ae2pr$workbenchItem();
        if (!(cell.getItem() instanceof AdvancedFilterCellItem)) {
            return;
        }
        AdvancedFilterCellItem.setBlacklist(cell, value);
        getHost().saveChanges();
    }

    @Unique
    private void ae2pr$setBlockDamage(Boolean enabled) {
        ItemStack cell = ae2pr$workbenchItem();
        if (!MatterCannonConfig.isEditableInWorkbench(cell)
                || !MatterCannonConfig.isServerConfigAllowingBlockDamage(cell)) {
            return;
        }
        MatterCannonConfig.setBlockDamageEnabled(cell, Boolean.TRUE.equals(enabled));
        getHost().saveChanges();
        broadcastChanges();
    }

    @Unique
    private ItemStack ae2pr$workbenchItem() {
        return ((CellWorkbenchMenu) (Object) this).getWorkbenchItem();
    }
}
